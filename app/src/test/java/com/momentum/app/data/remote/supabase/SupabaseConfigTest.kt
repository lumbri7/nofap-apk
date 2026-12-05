package com.momentum.app.data.remote.supabase

import java.util.Base64
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseConfigTest {

    private val encoder = Base64.getUrlEncoder().withoutPadding()

    private fun jwt(payload: String): String {
        val header = encoder.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val body = encoder.encodeToString(payload.toByteArray())
        return "$header.$body.signature"
    }

    @Test
    fun `empty credentials keep the app offline without creating a client`() {
        val config = SupabaseConfig("", "", "momentum", "auth")

        assertFalse(config.isConfigured)
        assertFalse(SupabaseConfig.looksLikeServiceRoleKey(""))
    }

    @Test
    fun `a valid url and publishable key configure cloud sync`() {
        val config = SupabaseConfig(
            url = "https://example.supabase.co",
            publishableKey = "sb_publishable_abc123",
            redirectScheme = "momentum",
            redirectHost = "auth",
        )

        assertTrue(config.isConfigured)
        assertTrue(config.redirectUrl == "momentum://auth")
    }

    @Test
    fun `malformed urls are not treated as configured`() {
        assertFalse(SupabaseConfig("not a url", "sb_publishable_abc", "momentum", "auth").isConfigured)
        assertFalse(SupabaseConfig("ftp://example.com", "sb_publishable_abc", "momentum", "auth").isConfigured)
        assertFalse(SupabaseConfig("https://example.supabase.co", "", "momentum", "auth").isConfigured)
    }

    @Test
    fun `a legacy service role jwt is rejected as a publishable key`() {
        val serviceRole = jwt("""{"role":"service_role","iss":"supabase"}""")
        val anon = jwt("""{"role":"anon","iss":"supabase"}""")

        assertTrue(SupabaseConfig.looksLikeServiceRoleKey(serviceRole))
        assertFalse(SupabaseConfig.looksLikeServiceRoleKey(anon))
        assertFalse(SupabaseConfig.looksLikeServiceRoleKey("sb_publishable_abc123"))
        assertFalse(SupabaseConfig.looksLikeServiceRoleKey("not.a.jwt"))
    }

    @Test
    fun `a configuration carrying a service role key is refused entirely`() {
        val config = SupabaseConfig(
            url = "https://example.supabase.co",
            publishableKey = jwt("""{"role":"service_role"}"""),
            redirectScheme = "momentum",
            redirectHost = "auth",
        )

        assertFalse(config.isConfigured)
    }

    @Test
    fun `new-format secret keys are rejected like a service role key`() {
        val secret = "sb_secret_abcdefghijklmnopqrstuvwxyz"
        val publishable = "sb_publishable_abcdefghijklmnopqrstuvwxyz"

        assertTrue(SupabaseConfig.looksLikeSecretKey(secret))
        assertTrue(SupabaseConfig.looksLikeSecretKey("  $secret  "))
        assertFalse(SupabaseConfig.looksLikeSecretKey(publishable))
        assertFalse(SupabaseConfig.looksLikeSecretKey(""))

        val config = SupabaseConfig(
            url = "https://example.supabase.co",
            publishableKey = secret,
            redirectScheme = "momentum",
            redirectHost = "auth",
        )

        assertFalse(config.isConfigured)
    }

    @Test
    fun `a publishable key with the secret prefix inside the name is not rejected`() {
        val config = SupabaseConfig(
            url = "https://example.supabase.co",
            publishableKey = "sb_publishable_sb_secret_not_a_secret",
            redirectScheme = "momentum",
            redirectHost = "auth",
        )

        assertTrue(config.isConfigured)
    }
}
