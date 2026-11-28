package com.rudnam.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.rudnam.app.core.ui.theme.RudnamTheme
import com.rudnam.app.navigation.RudnamNavHost

class MainActivity : ComponentActivity() {

    private val playUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { /* Play Flexible update handles download progress via InstallStateUpdatedListener */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as RudnamApplication).appContainer
        appContainer.appUpdateRepository.checkForUpdates(force = true)
        setContent {
            RudnamTheme {
                RudnamNavHost(
                    appContainer = appContainer,
                    onStartPlayUpdate = {
                        appContainer.appUpdateRepository.startPlayUpdate(playUpdateLauncher)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as RudnamApplication).appContainer.appUpdateRepository.checkForUpdates(force = false)
    }
}
