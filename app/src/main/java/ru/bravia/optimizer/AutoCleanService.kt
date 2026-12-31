package ru.bravia.optimizer

import android.app.ActivityManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import java.util.Locale

class AutoCleanService : Service() {

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_ON) {
                cleanBackgroundApps()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        registerReceiver(screenOnReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOnReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun cleanBackgroundApps() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val packages = packageManager.getInstalledApplications(0)
        val protectedKeywords = listOf(
            packageName,
            "sony",
            "google",
            "android",
            "leanback",
            "bluetooth",
            "wifi",
            "inputmethod"
        )

        for (appInfo in packages) {
            val pkg = appInfo.packageName
            val isProtected = protectedKeywords.any { pkg.lowercase(Locale.ROOT).contains(it) }
            if (!isProtected) {
                try {
                    am.killBackgroundProcesses(pkg)
                } catch (_: Exception) {
                }
            }
        }
    }
}
