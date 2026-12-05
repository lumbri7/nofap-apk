package com.momentum.app.data.remote.supabase

import com.momentum.app.BuildConfig
import java.net.URI
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Central Supabase configuration. Credentials are injected through Gradle BuildConfig and are
 * intentionally empty by default. A service-role key is rejected defensively.
 */
data class SupabaseConfig(
    val url: String,
    val publishableKey: String,
    val redirectScheme: String,
    val redirectHost: String,
) {
    val isConfigured: Boolean by lazy {
        url.isNotBlank() &&
            publishableKey.isNotBlank() &&
            isValidUrl(url) &&
            !looksLikeServiceRoleKey(publishableKey) &&
            !looksLikeSecretKey(publishableKey)
    }

    val redirectUrl: String
        get() = "$redirectScheme://$redirectHost"

    companion object {
        fun fromBuildConfig(): SupabaseConfig = SupabaseConfig(
            url = BuildConfig.SUPABASE_URL.trim(),
            publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim(),
            redirectScheme = BuildConfig.APP_LINK_SCHEME,
            redirectHost = BuildConfig.APP_LINK_HOST,
        )

        private fun isValidUrl(value: String): Boolean = runCatching {
            val uri = URI(value)
            uri.scheme in setOf("https", "http") && !uri.host.isNullOrBlank()
        }.getOrDefault(false)

        /**
         * Publishable keys are safe for clients. If someone accidentally supplies a legacy JWT
         * containing the service_role claim, refuse to initialize rather than shipping it.
         */
        internal fun looksLikeServiceRoleKey(key: String): Boolean = runCatching {
            val parts = key.split('.')
            if (parts.size != 3) return@runCatching false
            val payload = parts[1]
            val decoded = Base64.getUrlDecoder().decode(payload).decodeToString()
            val json = Json.parseToJsonElement(decoded).jsonObject
            json["role"]?.jsonPrimitive?.content == "service_role"
        }.getOrDefault(false)

        /**
         * New-format secret keys (`sb_secret_...`) are server-only and bypass RLS. They must never
         * be embedded in the APK, so reject them exactly like a legacy service-role JWT.
         */
        internal fun looksLikeSecretKey(key: String): Boolean =
            key.trim().startsWith("sb_secret_", ignoreCase = true)
    }
}
