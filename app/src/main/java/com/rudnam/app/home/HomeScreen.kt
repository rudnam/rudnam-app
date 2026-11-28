package com.rudnam.app.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rudnam.app.core.ui.components.FeatureCard
import com.rudnam.app.core.update.AppUpdateRepository
import com.rudnam.app.core.update.UpdateBannerState
import com.rudnam.app.feature.wakeping.data.WakePingRepository
import com.rudnam.app.feature.wakeping.data.WakePingSettings
import com.rudnam.app.feature.wakeping.domain.WakeWindowEvaluator
import com.rudnam.app.feature.wakeping.service.WakeDetectionService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    wakePingRepository: WakePingRepository,
    appUpdateRepository: AppUpdateRepository,
    onStartPlayUpdate: () -> Unit,
    onOpenWakePing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val wakeSettings by wakePingRepository.settingsFlow.collectAsStateWithLifecycle(
        initialValue = WakePingSettings()
    )
    val isServiceRunning by WakeDetectionService.isRunning.collectAsStateWithLifecycle()
    val updateBanner by appUpdateRepository.bannerState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text("Rudnam")
                        Text(
                            text = "Personal automation hub",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (updateBanner != UpdateBannerState.None) {
                item {
                    UpdateAvailableBanner(
                        state = updateBanner,
                        onUpdateClick = {
                            when (val current = updateBanner) {
                                is UpdateBannerState.PlayStoreAvailable -> onStartPlayUpdate()
                                UpdateBannerState.PlayStoreDownloaded ->
                                    appUpdateRepository.completePlayUpdate()
                                is UpdateBannerState.GitHubReleaseAvailable -> {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(current.release.downloadUrl)
                                    )
                                    runCatching { context.startActivity(intent) }
                                }
                                UpdateBannerState.None -> Unit
                            }
                        },
                        onDismissClick = { appUpdateRepository.dismissCurrentUpdate() }
                    )
                }
            }

            item {
                val windowText = "${WakeWindowEvaluator.formatMinutes(wakeSettings.windowStartMinutes)}–" +
                    WakeWindowEvaluator.formatMinutes(wakeSettings.windowEndMinutes)
                val lastSentText = wakeSettings.lastSentDate?.let { "Last sent: $it" } ?: "Not sent yet"

                FeatureCard(
                    title = "Wake-Up Ping",
                    subtitle = "First morning unlock email + optional sleep summary",
                    icon = Icons.Default.WbSunny,
                    statusLabel = if (isServiceRunning) "Listening" else if (wakeSettings.enabled) "Enabled" else "Off",
                    isActive = isServiceRunning || wakeSettings.enabled,
                    metadataLines = listOf(windowText, lastSentText),
                    onClick = onOpenWakePing
                )
            }
        }
    }
}

@Composable
private fun UpdateAvailableBanner(
    state: UpdateBannerState,
    onUpdateClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    val title: String
    val actionLabel: String
    val showLater: Boolean
    when (state) {
        is UpdateBannerState.PlayStoreAvailable -> {
            title = "Update available on Google Play"
            actionLabel = "Update"
            showLater = true
        }
        UpdateBannerState.PlayStoreDownloaded -> {
            title = "Update downloaded and ready"
            actionLabel = "Restart to install"
            showLater = false
        }
        is UpdateBannerState.GitHubReleaseAvailable -> {
            title = "Rudnam ${state.release.versionName} available"
            actionLabel = "Update"
            showLater = true
        }
        UpdateBannerState.None -> return
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            if (showLater) {
                TextButton(onClick = onDismissClick) {
                    Text("Later")
                }
            }
            FilledTonalButton(onClick = onUpdateClick) {
                Text(actionLabel)
            }
        }
    }
}
