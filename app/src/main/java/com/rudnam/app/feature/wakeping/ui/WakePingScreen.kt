package com.rudnam.app.feature.wakeping.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rudnam.app.AppContainer
import com.rudnam.app.feature.wakeping.domain.WakeWindowEvaluator
import com.rudnam.app.feature.wakeping.health.HealthConnectStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WakePingScreen(
    appContainer: AppContainer,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val viewModel: WakePingViewModel = viewModel(
        factory = WakePingViewModel.Factory(context, appContainer)
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPassword by remember { mutableStateOf(false) }
    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setServiceEnabled(true)
        } else {
            // Still allow starting the service; Android just won't show the foreground notification banner if denied.
            viewModel.setServiceEnabled(true)
        }
    }

    val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.refreshHealthConnectStatus()
    }

    LaunchedEffect(state.bannerMessage) {
        val message = state.bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearBanner()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Wake-Up Ping") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Service status & toggle card
            item {
                ServiceStatusCard(
                    enabled = state.settings.enabled,
                    isRunning = state.isServiceRunning,
                    lastSentDate = state.settings.lastSentDate,
                    lastStatus = state.settings.lastStatusMessage,
                    lastError = state.settings.lastErrorMessage,
                    onToggle = { wantEnabled ->
                        if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasPerm) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                return@ServiceStatusCard
                            }
                        }
                        viewModel.setServiceEnabled(wantEnabled)
                    }
                )
            }

            // 2. Health Connect card
            item {
                HealthConnectCard(
                    status = state.healthConnectStatus,
                    onGrantClick = {
                        healthConnectPermissionLauncher.launch(
                            appContainer.healthConnectSleepReader.requiredPermissions
                        )
                    },
                    onInstallClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=com.google.android.apps.healthdata")
                        )
                        runCatching { context.startActivity(intent) }
                    }
                )
            }

            // 3. Gmail & window settings card
            item {
                SettingsCard(
                    gmailAddress = state.gmailInput,
                    appPassword = state.appPasswordInput,
                    showPassword = showPassword,
                    subjectTag = state.subjectTagInput,
                    windowStartMinutes = state.windowStartMinutes,
                    windowEndMinutes = state.windowEndMinutes,
                    onGmailChanged = viewModel::onGmailChanged,
                    onAppPasswordChanged = viewModel::onAppPasswordChanged,
                    onToggleShowPassword = { showPassword = !showPassword },
                    onSubjectTagChanged = viewModel::onSubjectTagChanged,
                    onEditStartTime = { editingStartTime = true },
                    onEditEndTime = { editingEndTime = true },
                    onSave = viewModel::saveSettings
                )
            }

            // 4. Testing actions card
            item {
                TestingActionsCard(
                    isSendingTest = state.isSendingTest,
                    onSendTestEmail = viewModel::sendTestEmail,
                    onResetLock = viewModel::resetTodayLock
                )
            }
        }
    }

    if (editingStartTime) {
        TimePickerDialog(
            title = "Morning window start",
            initialMinutes = state.windowStartMinutes,
            onDismiss = { editingStartTime = false },
            onConfirm = { minutes ->
                viewModel.onWindowStartChanged(minutes)
                editingStartTime = false
            }
        )
    }

    if (editingEndTime) {
        TimePickerDialog(
            title = "Morning window end",
            initialMinutes = state.windowEndMinutes,
            onDismiss = { editingEndTime = false },
            onConfirm = { minutes ->
                viewModel.onWindowEndChanged(minutes)
                editingEndTime = false
            }
        )
    }
}

@Composable
private fun ServiceStatusCard(
    enabled: Boolean,
    isRunning: Boolean,
    lastSentDate: String?,
    lastStatus: String?,
    lastError: String?,
    onToggle: (Boolean) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wake Detection", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isRunning) {
                            "Foreground service active"
                        } else if (enabled) {
                            "Enabled (service starting)"
                        } else {
                            "Service stopped"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isRunning) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (isRunning) "LIVE" else "IDLE",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Last sent date: ${lastSentDate ?: "Never"}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (!lastStatus.isNullOrBlank()) {
                Text(
                    text = lastStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!lastError.isNullOrBlank()) {
                Text(
                    text = "Last error: $lastError",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun HealthConnectCard(
    status: HealthConnectStatus,
    onGrantClick: () -> Unit,
    onInstallClick: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Health Connect (Optional)", style = MaterialTheme.typography.titleMedium)
            val statusText = when (status) {
                HealthConnectStatus.AvailableAllGranted -> "Sleep & exercise permissions granted"
                is HealthConnectStatus.AvailablePartiallyGranted -> {
                    val sleepState = if (status.sleepGranted) "granted" else "not granted"
                    val exerciseState = if (status.exerciseGranted) "granted" else "not granted"
                    "Partial access (Sleep: $sleepState, Exercise: $exerciseState)"
                }
                HealthConnectStatus.AvailableNotGranted -> "Sleep & exercise permissions not granted yet"
                HealthConnectStatus.NotInstalled -> "Health Connect app not installed or needs update"
                HealthConnectStatus.NotSupported -> "Health Connect unavailable on this device"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (status) {
                HealthConnectStatus.AvailableNotGranted,
                is HealthConnectStatus.AvailablePartiallyGranted -> {
                    FilledTonalButton(onClick = onGrantClick) {
                        Text("Grant Sleep & Exercise Permissions")
                    }
                }
                HealthConnectStatus.NotInstalled -> {
                    OutlinedButton(onClick = onInstallClick) {
                        Text("Open Health Connect in Play Store")
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun SettingsCard(
    gmailAddress: String,
    appPassword: String,
    showPassword: Boolean,
    subjectTag: String,
    windowStartMinutes: Int,
    windowEndMinutes: Int,
    onGmailChanged: (String) -> Unit,
    onAppPasswordChanged: (String) -> Unit,
    onToggleShowPassword: () -> Unit,
    onSubjectTagChanged: (String) -> Unit,
    onEditStartTime: () -> Unit,
    onEditEndTime: () -> Unit,
    onSave: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Gmail & Window Settings", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = gmailAddress,
                onValueChange = onGmailChanged,
                label = { Text("Gmail Address (From & To)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = appPassword,
                onValueChange = onAppPasswordChanged,
                label = { Text("Google App Password") },
                singleLine = true,
                visualTransformation = if (showPassword) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = onToggleShowPassword) {
                        Icon(
                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = subjectTag,
                onValueChange = onSubjectTagChanged,
                label = { Text("Email Subject Tag") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onEditStartTime,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Start: ${WakeWindowEvaluator.formatMinutes(windowStartMinutes)}")
                }
                OutlinedButton(
                    onClick = onEditEndTime,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("End: ${WakeWindowEvaluator.formatMinutes(windowEndMinutes)}")
                }
            }

            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Settings")
            }
        }
    }
}

@Composable
private fun TestingActionsCard(
    isSendingTest: Boolean,
    onSendTestEmail: () -> Unit,
    onResetLock: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Testing & Diagnostics", style = MaterialTheme.typography.titleMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalButton(
                    onClick = onSendTestEmail,
                    enabled = !isSendingTest,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSendingTest) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Send Test Email")
                    }
                }

                OutlinedButton(
                    onClick = onResetLock,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Reset Today's Lock")
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
