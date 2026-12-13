package com.ibrahim.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives the Stop action from the study/reward notification. */
class StopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Lk.requestStop(context)
    }
}
