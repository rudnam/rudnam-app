package com.rudnam.app.feature.wakeping.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rudnam.app.RudnamApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val app = context.applicationContext as? RudnamApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.appContainer.wakePingRepository.settingsFlow.first()
                if (settings.enabled) {
                    WakeDetectionService.start(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
