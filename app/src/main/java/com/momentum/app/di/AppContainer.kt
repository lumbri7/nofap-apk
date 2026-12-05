package com.momentum.app.di

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.momentum.app.BuildConfig
import com.momentum.app.core.common.AppError
import com.momentum.app.core.common.ErrorKind
import com.momentum.app.core.common.Outcome
import com.momentum.app.core.time.MonotonicClock
import com.momentum.app.core.time.ServerTimeRepository
import com.momentum.app.core.time.ServerTimeSample
import com.momentum.app.core.time.TimeSource
import com.momentum.app.core.time.TrustedTimeProvider
import com.momentum.app.data.local.DataStoreSettingsRepository
import com.momentum.app.data.local.LocalDataCache
import com.momentum.app.data.remote.supabase.SupabaseAuthRepository
import com.momentum.app.data.remote.supabase.SupabaseClientProvider
import com.momentum.app.data.remote.supabase.SupabaseConfig
import com.momentum.app.data.remote.supabase.SupabaseMilestoneRepository
import com.momentum.app.data.remote.supabase.SupabaseProfileRepository
import com.momentum.app.data.remote.supabase.SupabaseServerTimeRepository
import com.momentum.app.data.remote.supabase.SupabaseStreakRepository
import com.momentum.app.data.repository.DemoAuthRepository
import com.momentum.app.data.repository.DemoMilestoneRepository
import com.momentum.app.data.repository.DemoProfileRepository
import com.momentum.app.data.repository.DemoStreakRepository
import com.momentum.app.data.repository.DemoWorld
import com.momentum.app.domain.model.DemoScenario
import com.momentum.app.domain.repository.AuthRepository
import com.momentum.app.domain.repository.ExportFormat
import com.momentum.app.domain.repository.MilestoneRepository
import com.momentum.app.domain.repository.ProfileRepository
import com.momentum.app.domain.repository.SettingsRepository
import com.momentum.app.domain.repository.StreakRepository
import com.momentum.app.domain.usecase.ExportBuilder
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class AppMode {
    CLOUD,
    DEMO,
}

class AndroidMonotonicClock : MonotonicClock {
    override fun wallClockMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeNanos(): Long = SystemClock.elapsedRealtimeNanos()
}

private class DemoServerTimeRepository(
    private val clock: MonotonicClock,
) : ServerTimeRepository {
    override suspend fun fetchServerTime(): Outcome<ServerTimeSample> = Outcome.Success(
        ServerTimeSample(
            serverEpochMillis = clock.wallClockMillis(),
            roundTripMillis = 0,
            source = TimeSource.DEMO,
        )
    )
}

/**
 * Manual dependency graph. Everything is constructor-injected and easy to replace in tests.
 * Demo components are in-memory and only reachable from debug builds.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val supabaseConfig: SupabaseConfig = SupabaseConfig.fromBuildConfig()
    val isCloudConfigured: Boolean get() = supabaseConfig.isConfigured

    private val cloudProvider = SupabaseClientProvider(appContext, supabaseConfig)
    private val cloudClient = cloudProvider.client
    val localCache: LocalDataCache = cloudProvider.cache

    private val clock: MonotonicClock = AndroidMonotonicClock()
    private val _mode = MutableStateFlow(AppMode.CLOUD)
    val mode: StateFlow<AppMode> = _mode.asStateFlow()

    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext)

    private val demoWorld = DemoWorld(clock)
    private val demoAuthRepository = DemoAuthRepository(demoWorld)
    private val demoProfileRepository = DemoProfileRepository(demoWorld)
    private val demoStreakRepository = DemoStreakRepository(demoWorld)
    private val demoMilestoneRepository = DemoMilestoneRepository(demoWorld)

    private val cloudAuthRepository = SupabaseAuthRepository(cloudClient, supabaseConfig)
    private val cloudProfileRepository = SupabaseProfileRepository(cloudClient, localCache)
    private val cloudStreakRepository = SupabaseStreakRepository(cloudClient, localCache)
    private val cloudMilestoneRepository = SupabaseMilestoneRepository(cloudClient)

    private val demoServerTimeRepository = DemoServerTimeRepository(clock)
    private val cloudServerTimeRepository = SupabaseServerTimeRepository(cloudClient)

    private val sessionServerTimeRepository = object : ServerTimeRepository {
        override suspend fun fetchServerTime(): Outcome<ServerTimeSample> =
            if (_mode.value == AppMode.DEMO) {
                demoServerTimeRepository.fetchServerTime()
            } else {
                cloudServerTimeRepository.fetchServerTime()
            }
    }

    val timeProvider = TrustedTimeProvider(clock, sessionServerTimeRepository)

    val authRepository: AuthRepository
        get() = if (_mode.value == AppMode.DEMO) demoAuthRepository else cloudAuthRepository

    val profileRepository: ProfileRepository
        get() = if (_mode.value == AppMode.DEMO) demoProfileRepository else cloudProfileRepository

    val streakRepository: StreakRepository
        get() = if (_mode.value == AppMode.DEMO) demoStreakRepository else cloudStreakRepository

    val milestoneRepository: MilestoneRepository
        get() = if (_mode.value == AppMode.DEMO) demoMilestoneRepository else cloudMilestoneRepository

    val isDemo: Boolean
        get() = _mode.value == AppMode.DEMO

    fun enterDemo(scenario: DemoScenario): Boolean {
        if (!BuildConfig.DEBUG) return false
        demoWorld.reset(scenario)
        _mode.value = AppMode.DEMO
        timeProvider.reset()
        return true
    }

    fun demoScenarioOnboardingState(): Boolean = demoWorld.profile.value.onboardingCompleted

    fun exitDemo() {
        _mode.value = AppMode.CLOUD
        timeProvider.reset()
    }

    fun now(): Instant = timeProvider.now()

    suspend fun syncTime() {
        timeProvider.synchronize()
    }

    fun exportFileName(format: ExportFormat): String =
        ExportBuilder.fileName(format, Instant.ofEpochMilli(clock.wallClockMillis()))

    suspend fun exportData(format: ExportFormat, destination: Uri): Outcome<Unit> {
        val profile = profileRepository.getProfile().getOrNull()
        val history = when (val result = streakRepository.getHistory()) {
            is Outcome.Success -> result.value
            is Outcome.Failure -> return result
        }
        val content = ExportBuilder.build(
            format = format,
            profile = profile,
            history = history,
            now = timeProvider.now(),
        )
        return try {
            withContext(Dispatchers.IO) {
                val stream = appContext.contentResolver.openOutputStream(destination)
                    ?: throw IOException("The selected destination could not be opened.")
                stream.bufferedWriter().use { it.write(content) }
            }
            Outcome.Success(Unit)
        } catch (error: Throwable) {
            Outcome.Failure(
                AppError(
                    ErrorKind.Unavailable,
                    "Couldn’t save the export. Choose another location and try again.",
                    error,
                )
            )
        }
    }
}
