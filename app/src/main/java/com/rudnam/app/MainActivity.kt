package com.rudnam.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rudnam.app.core.ui.theme.RudnamTheme
import com.rudnam.app.navigation.RudnamNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as RudnamApplication).appContainer
        setContent {
            RudnamTheme {
                RudnamNavHost(appContainer = appContainer)
            }
        }
    }
}
