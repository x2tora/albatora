package com.albatora.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.albatora.app.data.AlbaToraStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TrackerNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlbaToraStateHolder.getInstance(appContext).handleNotificationAction(action)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
