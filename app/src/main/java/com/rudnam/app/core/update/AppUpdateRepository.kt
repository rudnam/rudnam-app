package com.rudnam.app.core.update

import android.content.Context
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.rudnam.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateBannerState {
    data object None : UpdateBannerState
    data class PlayStoreAvailable(val availableVersionCode: Int) : UpdateBannerState
    data object PlayStoreDownloaded : UpdateBannerState
    data class GitHubReleaseAvailable(val release: GitHubReleaseUpdate) : UpdateBannerState
}

class AppUpdateRepository(
    context: Context,
    private val dataStore: DataStore<Preferences>
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManagerFactory.create(appContext)
    }

    private val _bannerState = MutableStateFlow<UpdateBannerState>(UpdateBannerState.None)
    val bannerState: StateFlow<UpdateBannerState> = _bannerState.asStateFlow()

    private var cachedPlayUpdateInfo: AppUpdateInfo? = null
    private var lastCheckMs: Long = 0L
    private var listenerRegistered = false

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            _bannerState.value = UpdateBannerState.PlayStoreDownloaded
        }
    }

    fun checkForUpdates(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastCheckMs < CHECK_INTERVAL_MS) return
        lastCheckMs = now

        if (isInstalledFromPlayStore()) {
            checkPlayStoreUpdate()
        } else {
            scope.launch {
                checkGitHubReleaseUpdate()
            }
        }
    }

    fun startPlayUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val info = cachedPlayUpdateInfo ?: return
        runCatching {
            if (!listenerRegistered) {
                appUpdateManager.registerListener(installStateListener)
                listenerRegistered = true
            }
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            )
        }
    }

    fun completePlayUpdate() {
        runCatching {
            appUpdateManager.completeUpdate()
        }
    }

    fun dismissCurrentUpdate() {
        val versionToDismiss = when (val current = _bannerState.value) {
            is UpdateBannerState.PlayStoreAvailable -> current.availableVersionCode
            is UpdateBannerState.GitHubReleaseAvailable -> current.release.versionCode
            else -> return
        }
        _bannerState.value = UpdateBannerState.None
        scope.launch {
            dataStore.edit { prefs ->
                prefs[KEY_DISMISSED_VERSION_CODE] = versionToDismiss
            }
        }
    }

    private fun checkPlayStoreUpdate() {
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                scope.launch {
                    val dismissed = dataStore.data.first()[KEY_DISMISSED_VERSION_CODE] ?: 0
                    when {
                        info.installStatus() == InstallStatus.DOWNLOADED -> {
                            _bannerState.value = UpdateBannerState.PlayStoreDownloaded
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) &&
                            info.availableVersionCode() > dismissed -> {
                            cachedPlayUpdateInfo = info
                            _bannerState.value = UpdateBannerState.PlayStoreAvailable(
                                availableVersionCode = info.availableVersionCode()
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun checkGitHubReleaseUpdate() {
        runCatching {
            val json = withContext(Dispatchers.IO) {
                val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Rudnam-Android")
                }
                try {
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.bufferedReader().use { it.readText() }
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            } ?: return

            val update = ReleaseVersionParser.parseLatestReleaseJson(
                json = json,
                currentVersionCode = BuildConfig.VERSION_CODE
            ) ?: return

            val dismissed = dataStore.data.first()[KEY_DISMISSED_VERSION_CODE] ?: 0
            if (update.versionCode > dismissed) {
                _bannerState.value = UpdateBannerState.GitHubReleaseAvailable(update)
            }
        }
    }

    private fun isInstalledFromPlayStore(): Boolean {
        return runCatching {
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                appContext.packageManager.getInstallSourceInfo(appContext.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getInstallerPackageName(appContext.packageName)
            }
            installer == PLAY_STORE_PACKAGE
        }.getOrDefault(false)
    }

    companion object {
        private const val PLAY_STORE_PACKAGE = "com.android.vending"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/rudnam/rudnam-app/releases/latest"
        private const val TIMEOUT_MS = 10_000
        private const val CHECK_INTERVAL_MS = 60 * 60 * 1000L // 1 hour
        private val KEY_DISMISSED_VERSION_CODE = intPreferencesKey("dismissed_update_version_code")
    }
}
