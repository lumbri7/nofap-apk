# MOMENTUM — Pre-Supabase Integration Audit

**Audit date:** 2026-12-01  
**Scope:** Android client, SQL migrations, RLS/RPC boundaries, account-deletion edge function, reinstall/offline behavior, and the README claims.  
**Constraint:** no live Supabase project or credentials were used. Cloud behavior was verified statically, with unit tests, and by executing the migrations and a behavioral SQL suite against a local PostgreSQL 18.7 instance.

## Verdict

The project is structurally ready for a first staging integration. One real error-mapping bug, several session/privacy edge cases, a trusted-time measurement flaw, and multiple database privilege gaps were fixed. No UI layout, navigation, visual theme, or feature was removed or redesigned.

The cloud path is **not end-to-end verified against a hosted Supabase project**. Instrumented Compose tests were **compiled but not executed** because no emulator/system image is available.

## Evidence

| Check | Result |
|---|---|
| `./gradlew test` | **BUILD SUCCESSFUL** — 73 tests, 0 failures, 0 errors, 10 test classes |
| `./gradlew assembleDebug` | **BUILD SUCCESSFUL** — `app/build/outputs/apk/debug/app-debug.apk` produced |
| `./gradlew assembleDebugAndroidTest` | **BUILD SUCCESSFUL** — instrumented APK compiled |
| `./gradlew connectedDebugAndroidTest` | **Not run** — no emulator/system image |
| SQL migrations on PostgreSQL 18 | All four migrations applied cleanly, including the rank unlock migration |
| Behavioral SQL suite | **PASSED** — RLS, grants, RPC transaction/validation, constraints, triggers, canonical rank thresholds, insert-only unlock history, cascade deletion |
| Hosted Supabase auth/RLS/RPC test | **Not performed** — no project or credentials |

## Verified findings

### 1. Schema and Kotlin models

All columns used by the client map to the SQL schema:

| SQL | Kotlin DTO | Domain use |
|---|---|---|
| `profiles.id`, `display_name`, `timezone`, `onboarding_completed`, `created_at`, `updated_at` | `ProfileDto` | `UserProfile`; `email` comes from the authenticated user |
| `streak_attempts.id`, `user_id`, `started_at`, `start_timezone`, `ended_at`, `end_reason`, `created_at`, `updated_at` | `StreakAttemptDto` | `StreakAttempt` |
| `relapse_events.id`, `user_id`, `attempt_id`, `occurred_at`, `reported_at`, `note`, `created_at` | `RelapseEventDto` | `RelapseEvent` |

`user_id` is decoded but intentionally not surfaced in the domain model because ownership comes from the session. `relapse_events.created_at` and `profiles.updated_at` are decoded but not displayed. No required column is missing from a DTO, and no DTO requires a column absent from SQL.

### 2. Reinstall and session recovery

- Sessions are persisted only through `EncryptedSessionManager` using AES/GCM with a non-exportable Android Keystore key.
- After a reinstall the encrypted session is absent, so the user signs in again.
- Bootstrap then calls `SupabaseProfileRepository.getProfile()` and `SupabaseStreakRepository.getHistory()`.
- Both repositories query Supabase with the authenticated user id. The local cache is used **only** when the mapped error is a network failure, and cached history is marked stale.
- Therefore the cloud row is the source of truth after reinstall; the cache cannot silently replace a successful cloud read.
- An explicit sign-out now clears the stored session even if the server revocation call fails, preventing the signed-out account from being restored on the next launch.

### 3. Timer and timestamp semantics

- Attempt starts and relapse instants are stored as UTC `Instant` values and `timestamptz` columns.
- The live display derives elapsed time from the stored start, anchored to `elapsedRealtimeNanos`, not a counter or wall-clock delta.
- `TrustedTimeProvider.synchronize()` now measures round-trip time with the monotonic clock. A wall-clock change during synchronization can no longer move the server anchor.
- A failed resynchronization keeps the previous monotonic anchor and marks it unsynchronized rather than jumping to the device clock.
- `start_streak` rejects a start more than five seconds in the future.
- `record_relapse` rejects an occurrence more than five seconds in the future or before the chapter start.

### 4. Relapse, duplicate protection, and history preservation

- `record_relapse` locks the attempt row, verifies ownership, rejects an ended chapter, updates `ended_at`/`end_reason = 'RELAPSE'`, and inserts the event in one transaction.
- It never creates a new attempt.
- `one_relapse_per_attempt` (unique index) and the composite owner foreign key enforce the invariants even outside the RPC.
- `one_active_streak_per_user` (partial unique index) enforces one active chapter per user, in addition to the RPC advisory lock and pre-check.
- A relapse updates the attempt but never deletes it, so prior chapters and earned milestones remain in history.
- The local SQL suite confirmed that a second relapse is rejected and that a cross-owner relapse insert fails the composite foreign key.

### 5. RLS, grants, and RPC security

Verified in the local SQL suite:

- RLS is enabled on all three tables.
- User A sees only A's profile, attempts, and relapses; B sees only B's.
- `anon` has no table access and no execute privilege on any MOMENTUM function.
- Among client roles, `authenticated` has read access to its tables, profile insert/update, and execute only on `get_server_time`, `start_streak`, and `record_relapse`. The server-side `service_role` retains its Supabase default execute grant.
- Trigger helpers `touch_updated_at()` and `handle_new_momentum_user()` are not executable by `anon` or `authenticated`; their triggers still fire correctly.
- Streak and relapse tables have no direct write grants and no write policies. Even after deliberately widening a write grant, INSERT was refused and UPDATE/DELETE affected zero rows.
- Mutation RPCs are `SECURITY DEFINER`, use `set search_path = ''`, derive identity from `auth.uid()`, and fully qualify referenced objects.
- A test using a stubbed `auth.uid()` confirmed the functions reject unauthenticated calls and cannot be pointed at another user's attempt.
- `get_server_time()` returns a value within one second of the database clock.

### 6. Account deletion

- `delete-account` accepts POST only, extracts the caller's bearer token, verifies it with `admin.auth.getUser(jwt)`, and deletes that verified user id.
- It never trusts a user id from the request body.
- The service-role key exists only in the Edge Function runtime; the Android app rejects both legacy JWT `service_role` keys and new `sb_secret_...` keys.
- On successful deletion the client clears the stored session and the per-user offline cache.
- Deleting `auth.users` cascades through profile, attempts, and relapses; this was executed against the local database.

### 7. Demo mode and offline cache

- Demo data is in-memory (`DemoWorld`), debug-only, and discarded on logout/process death.
- The offline cache is per-user, app-private, and excluded from Android backup and device transfer.
- On explicit sign-out the client cache for that user is removed.
- Cache writes are best-effort: a cache failure can no longer turn a successful cloud mutation or read into a user-visible failure.

## Fixes applied

| Area | Confirmed issue | Fix |
|---|---|---|
| Error mapping | Generic `"invalid"` matching ran before auth/PostgREST checks, so wrong-password errors could become “That time isn’t valid…”. | Replaced generic matching with typed `AuthErrorCode` mapping and specific server phrases. |
| Error mapping | PostgreSQL `23505` always became the active-streak message, including “chapter already ended”. | Ordered index/message checks; ended-chapter and one-relapse conflicts now map distinctly. |
| Sign-out | `supabase-kt` rethrows a failed `signOut()` without clearing the stored session, so the next launch could restore the account. | Explicit sign-out always calls `clearSession()` on failure; the ViewModel also clears the offline cache. |
| Account deletion | A failed post-deletion `signOut()` could leave the encrypted session and unencrypted cache behind. | Deletion clears the local session directly and purges the per-user cache after success. |
| Configuration | Legacy `service_role` JWTs were rejected, but new `sb_secret_...` keys were accepted. | Both privileged key formats are rejected; added tests. |
| Cache | A cache write exception could turn a successful cloud read/mutation into `Outcome.Failure`. | Cloud success is returned first; cache writes are wrapped as best-effort. |
| Trusted time | Round-trip time used `System.currentTimeMillis()`, so a clock change during sync distorted the anchor. | Round trip now uses `elapsedRealtimeNanos`. Added a regression test. |
| Error visibility | `AppUiState.dataError` was written but never displayed, hiding bootstrap, refresh, export, and deep-link failures. | Root scaffold now shows a Material 3 snackbar and clears the error after dismissal. |
| Cancellation | Several `catch (Throwable)` blocks swallowed coroutine cancellation. | Repositories and bootstrap rethrow `CancellationException`. |
| Deletion errors | Every non-401 edge-function failure could be reported as “function not deployed”. | HTTP 404, 503, 401, and other failures now get distinct messages. |
| SQL hardening | Supabase’s default function grants left trigger helpers and RPCs executable by `anon`; write policies remained on RPC-only tables. | Added hardened grant revokes, removed write policies, added one-relapse unique index and composite owner foreign key. |

## SQL verification details

The migrations were applied in order to a fresh local PostgreSQL 18.7 database with:

- a minimal `auth.users` table and stub `auth.uid()` reading the JWT claim;
- `anon`, `authenticated`, and `service_role` roles;
- Supabase-style default privileges granting new `public` functions/tables to those roles.

The behavioral suite then exercised, among other things:

- three auth users and trigger-created profiles;
- profile display-name fallback from metadata and email;
- RLS isolation between A and B;
- anon rejection for table reads and RPC execution;
- future, null, and invalid-timezone starts;
- duplicate active starts and a direct second active insert;
- future, before-start, over-length-note, null, duplicate, and cross-owner relapses;
- note trimming and transactional `ended_at` update;
- profile update ownership and the `updated_at` trigger;
- direct write denial, plus widened-grant defense in depth;
- one-relapse and composite-owner constraints;
- server-time drift;
- cascade deletion of auth users.

The hardening migration was also applied to a populated database created with only the first two migrations and containing an ended chapter, an active chapter, and a relapse. It preserved the rows and successfully added the new index, constraints, grants, and policy removals.

Result: `AUDIT SQL VERIFICATION PASSED`.

This is strong evidence for SQL behavior, but it is not a hosted Supabase test. Supabase’s actual PostgreSQL version, Auth schema, and default privileges should still be exercised in a staging project.

## Migrations to apply

Apply in this exact order:

1. `supabase/migrations/20261130000100_momentum_schema.sql`
2. `supabase/migrations/20261130000200_momentum_rpcs.sql`
3. `supabase/migrations/20261201000100_momentum_audit_hardening.sql`

The third migration is required. It re-asserts the function grant boundary (PUBLIC revokes alone do not remove Supabase’s explicit default grants), removes RPC-only write policies, adds the one-relapse unique index, and adds the composite owner foreign key.

If an existing project already has `relapse_events`, check for duplicate attempt ids before applying the third migration:

```sql
select attempt_id, count(*)
from public.relapse_events
group by attempt_id
having count(*) > 1;
```

No rows should be returned. A fresh project is unaffected.

## Residual risks and unverified items

- **No live Supabase run.** Auth emails, PKCE callbacks, hosted RLS behavior, and the deployed Edge Function remain to be exercised in staging.
- **PostgREST response shapes were not exercised over HTTP.** The client decodes `start_streak`/`record_relapse` composite results with `decodeSingle` and `get_server_time` as a scalar. The staging smoke test should confirm those shapes against the hosted PostgREST version.
- **Instrumented UI tests were compiled, not executed.** Run `./gradlew connectedDebugAndroidTest` on a device/emulator.
- **Offline cache is not separately encrypted.** It is app-private and backup-excluded but readable on a rooted/compromised device.
- **Offline sign-out cannot revoke the server refresh token.** It clears the local session immediately; the server token remains valid until expiry unless sign-out reaches Supabase.
- **Backdated timestamps are intentionally trusted.** A user can backdate their own chapter start or relapse within the validated bounds. This affects only their own history and is part of the product design.
- **Custom-scheme auth links** can be blocked by some email clients; verified HTTPS App Links would require a controlled domain.
- **Release hardening is pending.** Release signing and R8 are not configured.
- **No platform-level RPC rate limiting** is added beyond Supabase’s own limits. Users can only mutate their own rows.
- **Edge-function deletion is not retried automatically.** If the server deletes the account but the response is lost, the next unauthorized request will sign the client out; a later deletion attempt returns an auth error.

## Exact next setup steps

```bash
# 1. Link the project
supabase login
supabase init                      # only if supabase/config.toml is absent
supabase link --project-ref YOUR_PROJECT_REF

# 2. Apply all four migrations
supabase db push

# 3. Deploy account deletion
supabase functions deploy delete-account
```

In the Supabase dashboard:

1. Enable the Email provider.
2. Choose whether email confirmation is required.
3. Set a valid Site URL.
4. Add `momentum://auth` under **Authentication → URL Configuration → Redirect URLs**.
5. Keep PKCE enabled.

In the build environment, provide **only** a publishable key:

```bash
export SUPABASE_URL="https://YOUR_PROJECT_REF.supabase.co"
export SUPABASE_PUBLISHABLE_KEY="sb_publishable_..."
./gradlew clean assembleDebug
```

Never use `sb_secret_...` or a legacy `service_role` JWT in `BuildConfig`, `local.properties`, Gradle properties, or the APK.

Staging smoke test:

1. Sign up, confirm the email, and sign in.
2. Complete onboarding; confirm the profile row.
3. Start a chapter; confirm the UTC instant and IANA timezone in `streak_attempts`.
4. Record a relapse; confirm `ended_at`, `end_reason`, and one matching `relapse_events` row.
5. Try a second relapse and confirm the UI shows “chapter has already ended”.
6. Sign out and back in; confirm history is restored.
7. Clear app data/reinstall, sign in, and confirm history comes from the cloud.
8. Delete the account; confirm the auth user and all child rows are gone and the app returns to the signed-out state.
