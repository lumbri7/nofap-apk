package com.momentum.app.data.remote.supabase

import android.content.Intent
import android.net.Uri
import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import com.momentum.app.domain.model.AuthUser
import com.momentum.app.domain.repository.AuthRepository
import com.momentum.app.domain.repository.SignUpResult
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class SupabaseAuthRepository(
    private val client: SupabaseClient?,
    private val config: SupabaseConfig,
) : AuthRepository {

    override val isCloudConfigured: Boolean
        get() = client != null && config.isConfigured

    override val isDemo: Boolean = false

    override suspend fun restoreSession(): AuthUser? {
        val supabase = client ?: return null
        // Wait for the SDK to finish restoring the encrypted session, but do not hang startup.
        withTimeoutOrNull(8_000) {
            supabase.auth.sessionStatus.first { it !is SessionStatus.Initializing }
        }
        val active = supabase.auth.currentUserOrNull()?.toAuthUser()
        if (active != null) return active

        // When offline, the refresh can fail while a previously persisted session still exists.
        // Returning its user lets the app show cached progress with an honest offline indicator.
        return supabase.auth.sessionManager.loadSessionOrNull()?.user?.toAuthUser()
    }

    override suspend fun signIn(email: String, password: String): Outcome<AuthUser> = cloudCall {
        supabase.auth.signInWith(Email, redirectUrl = redirectUrlOrNull()) {
            this.email = email.trim()
            this.password = password
        }
        val user = supabase.auth.currentUserOrNull()
            ?: throw IllegalStateException("Sign-in completed without a session.")
        user.toAuthUser()
    }

    override suspend fun signUp(email: String, password: String): Outcome<SignUpResult> = cloudCall {
        supabase.auth.signUpWith(Email, redirectUrl = redirectUrlOrNull()) {
            this.email = email.trim()
            this.password = password
        }
        val current = supabase.auth.currentUserOrNull()?.toAuthUser()
        SignUpResult(
            user = current,
            requiresEmailConfirmation = current == null,
        )
    }

    override suspend fun signOut(): Outcome<Unit> {
        if (client == null || !config.isConfigured) {
            return Outcome.Failure(AppError.cloudNotConfigured())
        }
        return try {
            supabase.auth.signOut()
            Outcome.Success(Unit)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            // An explicit sign-out must be final even if revoking the server session fails
            // offline. supabase-kt otherwise rethrows without removing the stored session,
            // which would restore the same account on the next launch.
            runCatching { supabase.auth.clearSession() }
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }

    override suspend fun sendPasswordReset(email: String): Outcome<Unit> = cloudCall {
        supabase.auth.resetPasswordForEmail(
            email = email.trim(),
            redirectUrl = config.redirectUrl.takeIf { config.isConfigured },
        )
    }

    override suspend fun updatePassword(password: String): Outcome<Unit> = cloudCall {
        supabase.auth.updateUser {
            this.password = password
        }
    }

    override suspend fun deleteAccount(): Outcome<Unit> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        if (!config.isConfigured) return Outcome.Failure(AppError.cloudNotConfigured())
        return try {
            val response = supabase.functions.invoke("delete-account")
            if (!response.status.isSuccess()) {
                return Outcome.Failure(
                    AppError(
                        ErrorKind.Unavailable,
                        "Account deletion isn’t available yet. The secure deletion function hasn’t been deployed.",
                    )
                )
            }
            // The server has removed the account, so there is no session left to revoke.
            // Clearing locally avoids a pointless network call that can fail after deletion.
            runCatching { supabase.auth.clearSession() }
            Outcome.Success(Unit)
        } catch (error: CancellationException) {
            throw error
        } catch (error: RestException) {
            val failure = when (error.statusCode) {
                401 -> AppError.unauthorized()
                404 -> AppError(
                    ErrorKind.Unavailable,
                    "Account deletion isn’t available yet. Deploy the delete-account edge function first.",
                    error,
                )
                503 -> AppError(
                    ErrorKind.Unavailable,
                    "Account deletion isn’t configured on this Supabase project.",
                    error,
                )
                else -> AppError(
                    ErrorKind.Unavailable,
                    "The account couldn’t be deleted. Please try again or contact support.",
                    error,
                )
            }
            Outcome.Failure(failure)
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }

    override suspend fun handleDeepLink(url: String): Outcome<Unit> {
        val supabase = client ?: return Outcome.Failure(AppError.cloudNotConfigured())
        if (!config.isConfigured) return Outcome.Failure(AppError.cloudNotConfigured())

        val result = CompletableDeferred<Outcome<Unit>>()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        supabase.handleDeeplinks(
            intent = intent,
            onSessionSuccess = { result.complete(Outcome.Success(Unit)) },
            onError = { result.complete(Outcome.Failure(SupabaseErrorMapper.map(it))) },
        )
        return withTimeoutOrNull(10_000) { result.await() }
            ?: Outcome.Failure(
                AppError(
                    ErrorKind.Validation,
                    "This authentication link is incomplete or has expired. Request a new one.",
                )
            )
    }

    private val supabase: SupabaseClient
        get() = client ?: error("Supabase is not configured.")

    private fun redirectUrlOrNull(): String? = config.redirectUrl.takeIf { config.isConfigured }

    private inline fun <T> cloudCall(block: () -> T): Outcome<T> {
        if (client == null || !config.isConfigured) return Outcome.Failure(AppError.cloudNotConfigured())
        return try {
            Outcome.Success(block())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Outcome.Failure(SupabaseErrorMapper.map(error))
        }
    }
}

internal fun UserInfo.toAuthUser(): AuthUser {
    val metadata = userMetadata
    val nameFromMetadata = metadata?.get("display_name")?.toString()?.trim('"')
        ?: metadata?.get("name")?.toString()?.trim('"')
    return AuthUser(
        id = id,
        email = email,
        displayName = nameFromMetadata?.takeIf { it.isNotBlank() },
    )
}

/** Retrieves the active user id, falling back to the encrypted stored session for offline reads. */
internal suspend fun SupabaseClient.authenticatedUserId(): String? =
    auth.currentUserOrNull()?.id ?: auth.sessionManager.loadSessionOrNull()?.user?.id
