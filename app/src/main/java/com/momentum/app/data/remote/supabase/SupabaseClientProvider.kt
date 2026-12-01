package com.momentum.app.data.remote.supabase

import android.content.Context
import com.momentum.app.data.local.LocalDataCache
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest

class SupabaseClientProvider(
    private val context: Context,
    val config: SupabaseConfig,
) {
    /**
     * Lazily created only when both credentials are present and valid. The app remains fully usable
     * without Supabase, and a malformed configuration cannot crash startup.
     */
    val client: SupabaseClient? by lazy {
        if (!config.isConfigured) return@lazy null
        runCatching {
            createSupabaseClient(
                supabaseUrl = config.url,
                supabaseKey = config.publishableKey,
            ) {
                install(Auth) {
                    scheme = config.redirectScheme
                    host = config.redirectHost
                    flowType = FlowType.PKCE
                    alwaysAutoRefresh = true
                    sessionManager = EncryptedSessionManager(context.applicationContext)
                }
                install(Postgrest)
                install(Functions)
            }
        }.getOrNull()
    }

    val cache: LocalDataCache = LocalDataCache(context)
}
