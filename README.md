# MOMENTUM

A private, timestamp-first habit streak app for Android. MOMENTUM treats a streak as a **chapter**, not a number to protect: one honest start, a live timer derived from a stored instant, a permanent history, and a reset flow that never shames you and never starts a new chapter on your behalf.

Built with Kotlin, Jetpack Compose, Material 3 Expressive, MVVM, and a repository-driven unidirectional data flow. Supabase is optional: with empty credentials the app still runs, but it never pretends that cloud calls succeeded.

---

## Contents

- [What is implemented](#what-is-implemented)
- [Design](#design)
- [Architecture](#architecture)
- [Requirements](#requirements)
- [Build and run](#build-and-run)
- [Supabase setup](#supabase-setup)
- [Database and RPC design](#database-and-rpc-design)
- [Account deletion edge function](#account-deletion-edge-function)
- [Auth redirect and deep links](#auth-redirect-and-deep-links)
- [Demo mode](#demo-mode)
- [Time, dates, and milestones](#time-dates-and-milestones)
- [Privacy and security](#privacy-and-security)
- [Testing](#testing)
- [Known limitations](#known-limitations)
- [Final implementation report](#final-implementation-report)
- [Audit report](AUDIT_REPORT.md)
- [Licenses](#licenses)

---

## What is implemented

### Authentication and onboarding

- Welcome, sign-up, login, forgot-password, and reset-password screens.
- Supabase Auth with PKCE and a custom `momentum://auth` redirect.
- Session tokens encrypted with an AES/GCM key held in the Android Keystore.
- A two-step onboarding flow for display name and timezone.
- First-chapter setup with a start **now** or an honest backdated date/time.
- Future starts rejected; the one-active-chapter rule shown up front; timezone saved with the chapter.
- Deep-link handling for auth callbacks, including `singleTask` intent delivery.

### Live streak

- The stored UTC start timestamp is the single source of truth. Nothing increments a counter.
- One-second live display by default, with an optional ~100 ms precision mode.
- Time advances against `SystemClock.elapsedRealtimeNanos()`, anchored to trusted Supabase server time — winding the device clock forward or backward does not move the timer.
- Re-sync on launch, on resume, and immediately before start/relapse mutations.
- Honest local/offline and cloud-sync indicators.
- Works across process death, app restart, and session restoration from encrypted storage.

### Journey and recovery

- Month calendar with previous/next navigation, locale-aware week start, leap-year support, active/past chapter ranges, and relapse markers.
- Day detail showing chapters and notes for the selected day.
- Insights and chapter history built from actual attempts; gaps between chapters are excluded.
- Relapse confirmation with optional occurrence time and a 500-character note.
- A recovery screen that preserves every record and never auto-starts the next chapter.
- New chapter setup is always a deliberate user action.

### Ranks and achievements

- Exactly ten rank milestones, in one progression:
  - **LEVEL 1, LEVEL 2, LEVEL 3, LEVEL 4, LEVEL 5:** 1, 3, 7, 15, 21 completed days.
  - **CROWN, ACE, ACE MASTER, ACE DOMINATOR, CONQUEROR:** 30, 45, 60, 120, 365 completed days.
- One completed day is exactly **86,400,000 milliseconds** of the active chapter. Ranks never use calendar dates, mutable counters, or an invented LEVEL 0.
- The live rank, next rank, remaining whole days, and progress are derived from the trusted chapter start on every timer tick, app open, foreground, login, restart, and cloud restore.
- Ten original Compose Canvas emblems: sprout, flame, shield, mountain, star, three-peak crown, Ace with spade, laurel Ace, crowned lightning Ace, and trophy with laurel and summit.
- Completed chapters keep their earned ranks forever. A reset starts a new chapter at zero but can earn the same ranks again; unlock rows are unique per chapter and rank.
- Tiered unlock celebrations respect reduced-motion and haptics settings. The unlock event is persisted, while a local seen-key prevents repeat celebrations.
- Debug/demo builds expose eleven preview states (no rank plus every rank) without touching production data.

### Profile and settings

- Initials avatar, display name editing, email, and chapter statistics.
- Dark, light, and system themes, plus optional accent choices.
- 12/24-hour clock, timezone display, timer precision, and haptics.
- JSON and CSV export through the Storage Access Framework document picker.
- Privacy screen, sign-out, and server-side account deletion with an unavailable state when the edge function or cloud project is not configured.
- Four bottom-tab destinations: **Home**, **Journey**, **Ranks**, **Profile**. No bottom navigation on auth, onboarding, setup, relapse, or recovery screens.

### Offline and failure behavior

- App-private cached profile and history for offline viewing, clearly marked stale.
- Mutations require a working connection; failures are surfaced in a snackbar, never faked.
- Empty/malformed Supabase credentials leave cloud features unavailable without crashing startup.
- Legacy JWT keys carrying the `service_role` claim and new-format `sb_secret_...` keys are defensively rejected by the app.
- Explicit sign-out clears the stored session even when the server cannot be reached, and removes the per-user offline cache.
- Cache writes are best-effort; a local cache failure cannot turn a successful cloud operation into an error.

---

## Design

MOMENTUM uses a near-black AMOLED-first palette, restrained glows, fine hairlines, and a calm typographic hierarchy.

| Token | Value |
|---|---|
| Background | `#080C12` |
| Surface | `#111922` |
| Elevated surface | `#18232D` |
| Mint primary | `#55E6BD` |
| Blue secondary | `#65C9F5` |
| Violet accent | `#9885FF` |
| Gold milestone | `#E7B75D` |
| Primary text | `#F5F7FA` |
| Secondary text | `#A1ADB9` |
| Muted text | `#687887` |

- Dark theme is the default; light and system-following themes are available.
- Optional accents are centralized in the design system.
- Typography uses bundled **Manrope** for UI and **Sora** for timer numerals.
- Branding is centralized in resources and `MomentumLogo`; the launcher icon is a native adaptive vector with a splash screen.
- Milestone badges are drawn with Compose Canvas, not remote images.

---

## Architecture

```
app/src/main/java/com/momentum/app/
├── core/
│   ├── common/        Outcome and human-readable AppError
│   ├── design/        Theme, tokens, components, timer, badges, branding
│   └── time/          StreakTimerEngine, trusted time, formatters
├── domain/
│   ├── model/         Profile, attempt, relapse, rank milestones, settings
│   ├── repository/    Auth, profile, streak, milestone, settings contracts
│   └── usecase/       Milestone engine, stats, calendar, validation, export
├── data/
│   ├── local/         DataStore settings and app-private offline cache
│   ├── remote/        Supabase client, auth, repositories, encryption, DTOs
│   └── repository/    In-memory seeded demo repositories
├── di/                Manual AppContainer dependency graph
├── feature/           One package per screen plus its ViewModel
├── MainActivity.kt
└── MomentumApplication.kt
```

- **UDF:** screens render immutable `UiState`; ViewModels expose `StateFlow`; events flow back as callbacks.
- **Repositories:** UI never talks to Supabase directly. Interfaces live in `domain/repository`.
- **DI:** manual constructor injection via `AppContainer`; no annotation processor or service locator.
- **Ticker isolation:** the live timer uses a dedicated StateFlow and monotonic clock, so seconds update without rebuilding the rest of the app state.
- **Single module:** deliberately small and easy to navigate, with strict package boundaries.
- **Version catalog:** all dependency and plugin versions are in `gradle/libs.versions.toml`.

---

## Requirements

- **JDK 21** (verified with JDK 21.0.13).
- **Android SDK Platform 37.1** (compile SDK 37 minor 1). `minSdk` is 26, `targetSdk` is 37.
- Android Studio with a recent AGP-compatible version, or the included Gradle wrapper.
- A device/emulator running Android 8.0 (API 26) or newer.
- Optional: Supabase CLI and a Supabase project for cloud sync.

The build was verified with:

- Gradle 9.9.3 (wrapper)
- Android Gradle Plugin 9.5.3
- Kotlin 2.4.21
- Compose BOM 2026.11.01 / Material 3 1.5.0

---

## Build and run

### 1. Configure the SDK

Create `local.properties` in the repository root (never commit it):

```properties
sdk.dir=/path/to/Android/Sdk
```

### 2. Build

```bash
./gradlew assembleDebug
```

The APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 3. Install and launch

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.momentum.app.debug/com.momentum.app.MainActivity
```

The debug application ID includes `.debug`.

### 4. Empty credentials are supported

With no Supabase credentials the app:

- starts normally and exposes no cloud client;
- explains that cloud sync is not configured on the welcome screen;
- keeps demo mode available in debug builds;
- never displays a fake successful sign-up, sync, or account deletion.

### 5. Provide Supabase credentials

Credentials are compiled into `BuildConfig`. Set them through any one of these, in order of precedence:

1. Gradle property: `-PSUPABASE_URL=... -PSUPABASE_PUBLISHABLE_KEY=...`
2. Environment variable: `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`
3. `local.properties`:

```properties
SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_xxxxxxxxxxxxxxxxx
```

Then rebuild:

```bash
./gradlew clean assembleDebug
```

> **Only a publishable/anon key belongs in the Android app.** Never put a service-role key in `local.properties`, Gradle properties, `BuildConfig`, source control, or the APK. The service-role key is required only by the deployed edge function, where Supabase injects it at runtime.

The app rejects a legacy JWT publishable key whose payload contains `"role":"service_role"` and rejects new-format `sb_secret_...` keys. That is a safety net, not a substitute for keeping secrets out of the client.

---

## Supabase setup

### 1. Create and link a project

```bash
supabase login
supabase init          # only if supabase/config.toml does not exist yet
supabase link --project-ref YOUR_PROJECT_REF
```

### 2. Apply the migrations

The migrations are ordered and idempotent enough to re-run safely in a fresh project:

```bash
supabase db push
```

Or paste these files into the Supabase SQL editor in order:

1. `supabase/migrations/20261130000100_momentum_schema.sql`
2. `supabase/migrations/20261130000200_momentum_rpcs.sql`
3. `supabase/migrations/20261201000100_momentum_audit_hardening.sql`
4. `supabase/migrations/20261205000100_milestone_unlocks.sql`

The first migration creates tables, indexes, triggers, RLS policies, and grants. The second creates trusted-time and mutation RPCs. The third tightens function grants, removes direct-write policies from RPC-only tables, and adds the one-relapse and owner-consistency constraints. The fourth seeds the ten stable rank definitions and adds insert-only, owner-scoped unlock history. **Apply all four.**

If the project already contains `relapse_events` rows, verify that no chapter has more than one reset before adding the unique index:

```sql
select attempt_id, count(*)
from public.relapse_events
group by attempt_id
having count(*) > 1;
```

No rows should be returned on a healthy database.

### 3. Configure Auth

In the Supabase dashboard:

1. Enable the **Email** provider.
2. Decide whether email confirmation is required. When it is on, sign-up returns a confirmation state instead of an immediate session; the app explains this rather than pretending the user is signed in.
3. Set the **Site URL** to any valid project/app URL.
4. Add this redirect URL under **Authentication → URL Configuration → Redirect URLs**:

```text
momentum://auth
```

5. Keep the PKCE flow enabled (the app configures PKCE in the SDK).

### 4. Deploy the deletion edge function

```bash
supabase functions deploy delete-account
```

Then rebuild the Android app if you changed credentials. Account deletion now calls the deployed function; if it is missing or the project is unconfigured, the app reports the unavailable state and does not simulate deletion.

### 5. Verify the cloud path

1. Sign up with email/password.
2. Complete onboarding.
3. Start a chapter.
4. Confirm the row in `public.streak_attempts` has the expected UTC instant and IANA timezone.
5. Record a relapse; confirm `ended_at`, `end_reason = 'RELAPSE'`, and a matching row in `public.relapse_events`.
6. After the first completed day, confirm a row in `public.milestone_unlocks` with `unlocked_at = started_at + interval '1 day'` and `milestone_id = 'LEVEL_1'`. The same `(attempt_id, milestone_id)` pair must never appear twice.
7. Relapse, start a new chapter, and confirm the old unlock rows remain while the new chapter starts at zero and can earn its own rows.
8. Sign out and back in; confirm the chapter, unlock history, and current rank are restored.
9. Export JSON/CSV from Settings and inspect the downloaded files.

---

## Database and RPC design

### Tables

| Table | Purpose |
|---|---|
| `public.profiles` | One row per auth user; display name, IANA timezone, onboarding state |
| `public.streak_attempts` | Immutable start; nullable end; original timezone; end reason |
| `public.relapse_events` | Timestamped reset with optional note, linked to its attempt |
| `public.milestone_definitions` | Ten stable rank ids, display names, elapsed-day thresholds, and order |
| `public.milestone_unlocks` | Permanent unlock history, one row per `(attempt_id, milestone_id)` |

Key constraints and indexes:

- `one_active_streak_per_user` — partial unique index on `(user_id) WHERE ended_at IS NULL`, making duplicate active chapters impossible even under concurrency.
- `streak_attempts_user_started_idx` — history lookup by user and start time.
- `relapse_events_user_occurred_idx` — timeline lookup by user and occurrence time.
- `one_relapse_per_attempt` — unique index on `relapse_events(attempt_id)`, so a chapter can never have two reset events.
- `relapse_events_attempt_owner_fk` — composite foreign key on `(attempt_id, user_id)`, so a reset cannot belong to a different user than its chapter.
- `milestone_unlocks_attempt_milestone_key` — unique `(attempt_id, milestone_id)`, so retries and multiple devices cannot duplicate an unlock.
- `milestone_unlocks_attempt_owner_fk` — composite foreign key on `(attempt_id, user_id)`, so an unlock cannot belong to a different user than its chapter.
- A `BEFORE INSERT` trigger derives `unlocked_at` from the server-owned chapter start and the catalog threshold, validates that the threshold has passed, and rejects owner mismatches. It uses absolute 86,400-second intervals, so DST cannot stretch a rank day.
- Check constraints for end-after-start, valid end reasons, note length, display-name length, non-blank timezones, stable rank ids, positive thresholds, and unique rank order.
- A trigger creates a profile when an `auth.users` row is inserted, with a defensive client-side fallback. Trigger helper functions are not executable by client roles.

### Identity and RLS

- Every row carries `user_id` (or `id` for profiles) tied to `auth.users(id)` with `ON DELETE CASCADE`.
- RLS is enabled on all five tables.
- Profile policies compare ownership to `auth.uid()` for select, insert, and update (delete is not granted to the client); identity is never accepted from a client-supplied user id. Streak, relapse, and unlock tables expose owner-scoped read policies.
- Direct writes to `streak_attempts` and `relapse_events` are not granted to `authenticated`, and their write policies are removed; mutations must use the RPCs. Even if a write grant were added accidentally, RLS still refuses or filters the operation.
- `milestone_unlocks` is **insert-only** for `authenticated`: select and insert are granted, but update and delete are neither granted nor given policies. An earned rank is immutable. The canonical timestamp trigger prevents fabricated thresholds.
- `milestone_definitions` is select-only for signed-in users and cannot be changed from the client.
- Table privileges are explicitly revoked from `anon` and `authenticated` and then narrowed. `anon` has no table access.
- Trigger helper functions are revoked from `public`, `anon`, and `authenticated`; triggers still fire normally.

### RPCs

All functions are `SECURITY DEFINER` with `set search_path = ''`, use fully qualified object names, and derive identity from `auth.uid()`.

| Function | Behavior |
|---|---|
| `get_server_time()` | Returns `now()` as a trusted anchor for the live timer |
| `start_streak(p_started_at, p_timezone)` | Validates timezone and future start, takes an advisory lock, rejects an existing active chapter, inserts exactly one active attempt |
| `record_relapse(p_attempt_id, p_occurred_at, p_note)` | Locks and verifies ownership, rejects an already-ended chapter, timestamps before the start, or a future reset, ends the chapter, and inserts the relapse event in the same transaction |

`record_relapse` **never creates a new streak**. A new chapter remains an explicit user action.

Execution is revoked from `public`, `anon`, and `authenticated`, then granted to `authenticated`. The server-side `service_role` retains its Supabase default grant. This matters because Supabase grants `EXECUTE` on new functions to those roles by default; revoking from `public` alone does not remove those explicit grants.

---

## Account deletion edge function

Source: `supabase/functions/delete-account/index.ts`

- Accepts `POST` only.
- Reads the caller's bearer token and verifies it with `admin.auth.getUser(jwt)`.
- Deletes **that verified user**, never a user id supplied in the request body.
- Uses `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` from the Supabase Edge Function runtime.
- Returns `503 deletion_unavailable` when runtime secrets are missing.
- Deletion of `auth.users` cascades through profiles and all history.
- The service-role key never enters the Android client.

Deploy:

```bash
supabase functions deploy delete-account
```

> **Security warning:** the service-role key bypasses RLS. Keep it only in the Supabase project's server-side function environment. Do not paste it into the app, commit it, log it, or send it to a device.

---

## Auth redirect and deep links

- Scheme: `momentum`
- Host: `auth`
- Full redirect: `momentum://auth`
- The value is centralized in `BuildConfig.APP_LINK_SCHEME` / `APP_LINK_HOST` and the manifest's `auth_link_scheme` / `auth_link_host` resources.
- Auth emails use the redirect for confirmation and password recovery.
- `MainActivity` is `singleTask` and forwards new intents to the deep-link handler.

Add `momentum://auth` to the Supabase redirect allow list. Because this is a custom scheme rather than a verified HTTPS App Link, some email clients or browsers may not open it directly; if that happens, open the link on the same device with the app installed.

---

## Demo mode

Demo mode is available **only in debug builds** and is entered from the unconfigured welcome screen. It offers three seeds:

- **Full journey** — five chapters, four completed, realistic relapse notes, and an active chapter.
- **Onboarding** — starts from the first-run flow.
- **First chapter** — starts from the one-time streak setup.

Properties:

- All data lives in memory and is never sent to Supabase.
- A persistent banner states that demo data is temporary and cloud sync is unconfigured.
- No cloud success is fabricated; demo auth operations that imply a server return honest failure.
- Existing seeded ranks are pre-marked as seen, so only newly earned ranks celebrate.
- The Ranks screen exposes debug-only preview buttons for **no rank** and all ten rank thresholds. Each preview swaps only the temporary demo world; production history is untouched.
- Leaving demo mode or killing the process discards demo data.

---

## Time, dates, and milestones

- Instants are stored in UTC (`Instant`, `timestamptz`).
- The chapter's original IANA timezone is stored alongside the start.
- The timer derives elapsed time from the stored instant, never from a mutable day counter.
- `TrustedTimeProvider` anchors server time to `elapsedRealtimeNanos`. The wall clock is used only before the first successful sync or for display formatting in the selected timezone.
- A failed resync keeps the previous monotonic anchor but marks it unsynchronized, so the timer neither jumps nor claims fresh trust.
- Future starts and relapses are rejected with a small (5 s) server-side skew allowance.
- A completed rank day is exactly `86,400,000` milliseconds of elapsed chapter time. `completedDays = floor(elapsedMillis / 86_400_000)` from the trusted start; calendar dates, local midnight, DST, month length, and leap days never change a threshold.
- Rank unlocks are recalculated from stored chapter starts. On app open and foreground, every milestone crossed while the app was closed is derived and persisted; live ticks do the same while the app is open. The database canonicalizes each unlock timestamp from the chapter start.
- Stats count real chapter durations and exclude gaps between chapters.

---

## Privacy and security

- No analytics, ads, or third-party tracking SDKs.
- No passwords are stored by the app; Supabase Auth owns credentials.
- Session tokens are AES/GCM-encrypted with a non-exportable Android Keystore key.
- Auth preferences and the offline cache are excluded from Android backup.
- The offline cache is app-private and per-user; it remains on the device for offline continuity, is excluded from Android backup, and is removed on explicit sign-out or account deletion.
- Explicit sign-out clears the local encrypted session even when the server revocation call fails; the offline cache is removed too.
- RLS and ownership checks protect every cloud row; RPC-only tables reject direct client writes.
- New-format `sb_secret_...` keys and legacy `service_role` JWTs are rejected at configuration time.
- Account deletion is server-side and verified by the caller's JWT.
- The app can be fully explored without creating an account (debug demo mode).

---

## Testing

### Local unit tests

```bash
./gradlew test
```

Covers:

- timer breakdown, monotonic anchoring, server-time trust and fallback, and wall-clock changes during synchronization;
- future/backdated starts, relapse bounds, note length, input validation;
- ten stable rank ids and thresholds, 23h59m59s, exact thresholds from 1 through 365 days, and ±1 ms boundary checks;
- rank progress, next-rank remaining time, CONQUEROR finality, empty state, and future-start honesty;
- historical rank preservation across relapses and new chapters, multi-milestone catch-up, duplicate suppression, persisted unlock timestamps, and celebration seen-keys;
- debug preview coverage for no rank and all ten ranks;
- statistics including gap exclusion and malformed data;
- leap-year calendars, future-day handling, day lookup, and timezone boundaries;
- demo repository seeding, rank previews, idempotent demo unlocks, conflicts, relapse flow, and honest cloud failures;
- JSON/CSV export shape, quoting, and duration calculations;
- empty/malformed Supabase config, legacy service-role rejection, and `sb_secret_...` rejection;
- auth/PostgREST error mapping, including wrong-password, already-ended chapter, active-streak, and duplicate-relapse cases.

### Compose UI tests

Compiled into:

```text
app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

Run on a connected device/emulator:

```bash
./gradlew connectedDebugAndroidTest
```

The tests cover the empty and active Home states, timestamp-derived timer text, Journey calendar/insights presence, the ten-rank progression, current-rank highlighting, the empty rank state, and the debug preview panel. They are not claimed as executed unless a device was actually attached.

### Build verification

```bash
./gradlew assembleDebug
./gradlew assembleDebugAndroidTest
```

---

## Known limitations

- **No live Supabase project was connected in this environment.** SQL migrations, RLS/RPC behavior, and rank-threshold enforcement were executed against a local PostgreSQL 18 simulation; hosted auth, email delivery, PostgREST response shapes, and the deployed edge function still need a staging run.
- **Instrumented UI tests were compiled but not executed in this environment**; no Android emulator/system image was available. Run `./gradlew connectedDebugAndroidTest` on a device to execute them.
- Release signing is intentionally not configured. Add a private keystore and signing config before publishing.
- Release minification is disabled by default; enable R8 and test the release build before shipping.
- Email confirmation behavior depends on the Supabase project's Auth settings.
- Custom-scheme auth links (`momentum://auth`) can be blocked by some email clients; verified HTTPS App Links would require a controlled domain.
- Offline mode is read-only. Starts and relapses require connectivity and trusted server time; the app reports this honestly rather than queueing mutations.
- The offline cache is app-private but not separately encrypted; only auth tokens use Keystore-backed encryption.
- Account deletion requires the edge function to be deployed; without it, the UI reports deletion as unavailable.
- Demo mode is debug-only and intentionally ephemeral.

---

## Final implementation report

### Status

Implemented end-to-end in a single Android app module, with a separate Supabase schema/RPC layer and a deletion edge function.

### Delivered

- [x] Kotlin + Jetpack Compose + Material 3 Expressive UI with an AMOLED-first design system.
- [x] MVVM, repository pattern, UDF, and separate UI/domain/data layers.
- [x] Gradle Kotlin DSL with a version catalog, `minSdk 26`, `targetSdk 37`.
- [x] Empty-credential startup without crashes; lazy Supabase client; publishable-key-only configuration.
- [x] Auth screens, encrypted session persistence, PKCE, and deep-link handling.
- [x] Onboarding and first-chapter setup with now/backdated start, future rejection, timezone capture, and one-active-chapter enforcement.
- [x] Live timestamp-derived timer with optional high precision, monotonic/server anchoring, resync on lifecycle and mutation, and honest sync state.
- [x] Ten stable rank milestones with exact 24-hour thresholds, live progress, original Canvas emblems, tiered one-time celebrations, debug previews, and permanent per-chapter unlock history.
- [x] Journey calendar, day detail, insights, chapter history, relapse confirmation, and recovery flow that never auto-starts a streak.
- [x] Profile, theming, accents, clock/precision/haptics settings, JSON/CSV export via document APIs, privacy screen, sign-out, and secure deletion.
- [x] SQL migrations with tables, indexes, partial unique active chapter, one-relapse enforcement, owner-consistency constraints, ten-rank catalog, insert-only unlock history, canonical threshold trigger, RLS, restricted grants, and security-definer RPCs.
- [x] Edge function scaffold for JWT-verified server-side account deletion.
- [x] Debug-only demo mode with three scenarios, eleven rank preview states, and explicit temporary/unconfigured messaging.
- [x] Unit tests and Compose UI tests.
- [x] README covering setup, migrations, deployment, redirects, security, and verification.

### Verification performed

| Command | Result |
|---|---|
| `./gradlew test` | **BUILD SUCCESSFUL** — 73 unit tests, 0 failures, 0 errors across 10 test classes |
| `./gradlew assembleDebug` | **BUILD SUCCESSFUL** — `app/build/outputs/apk/debug/app-debug.apk` produced |
| `./gradlew assembleDebugAndroidTest` | **BUILD SUCCESSFUL** — `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` produced |
| `./gradlew connectedDebugAndroidTest` | **Not run** — no emulator/system image was available in this environment |
| Local PostgreSQL 18 migration + behavioral suite | **PASSED** — all four migrations, RLS, grants, RPC validation, rank thresholds, canonical timestamps, insert-only unlock history, duplicate suppression, and cascade deletion |

The detailed pre-integration audit, including the fixes above and the remaining staging risks, is in [`AUDIT_REPORT.md`](AUDIT_REPORT.md).

### Honest caveats

- Instrumented Compose tests were **compiled, not run**, because this environment had no emulator/system image.
- There is no live Supabase project attached to this workspace, so cloud flows were verified by code inspection, local unit tests, a local PostgreSQL RLS/RPC suite, and build success — not against a deployed backend.
- No release APK was signed or published.

---

## Licenses

Bundled font licenses are in [`licenses/`](licenses/):

- Manrope — SIL Open Font License 1.1
- Sora — SIL Open Font License 1.1
