package com.rudnam.app.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rudnam.app.core.ui.components.FeatureCard
import com.rudnam.app.feature.wakeping.data.WakePingRepository
import com.rudnam.app.feature.wakeping.data.WakePingSettings
import com.rudnam.app.feature.wakeping.domain.WakeWindowEvaluator
import com.rudnam.app.feature.wakeping.service.WakeDetectionService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    wakePingRepository: WakePingRepository,
    onOpenWakePing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wakeSettings by wakePingRepository.settingsFlow.collectAsStateWithLifecycle(
        initialValue = WakePingSettings()
    )
    val isServiceRunning by WakeDetectionService.isRunning.collectAsStateWithLifecycle()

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
