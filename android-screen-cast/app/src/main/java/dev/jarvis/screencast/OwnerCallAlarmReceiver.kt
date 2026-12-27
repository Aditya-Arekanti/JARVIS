package dev.jarvis.screencast

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class OwnerCallAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val message = intent.getStringExtra(OwnerCallBridgeService.EXTRA_MESSAGE)
            ?: "Your scheduled JARVIS reminder."
        OwnerAlertNotifications.show(context, message, "JARVIS reminder")
    }
}
