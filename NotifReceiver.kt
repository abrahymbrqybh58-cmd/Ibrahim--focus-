package com.ibrahim.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles notification taps and notification-provided pause commands. */
class NotifReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_PAUSE -> Lk.setCommand(context, "pz")
            else -> {
                val open = Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                context.startActivity(open)
            }
        }
    }

    companion object {
        const val ACTION_OPEN = "com.ibrahim.focus.action.NOTIFICATION_OPEN"
        const val ACTION_PAUSE = "com.ibrahim.focus.action.NOTIFICATION_PAUSE"
    }
}
