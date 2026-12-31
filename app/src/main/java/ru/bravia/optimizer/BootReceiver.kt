package ru.bravia.optimizer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            try {
                context.startService(Intent(context, AutoCleanService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
