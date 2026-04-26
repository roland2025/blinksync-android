package ee.incubator.blinksync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import android.app.Activity

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // No version check needed: NotificationChannel is native to API 26+
        val channel = NotificationChannel(
            "ping_channel", "ping service", NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)

        // No version check needed: startForegroundService is native to API 26+
        startForegroundService(Intent(this, LogService::class.java))

        finish()
    }
}
