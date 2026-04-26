package ee.incubator.blinksync

import android.app.*
import android.content.*
import android.os.*
import android.util.Log
import android.annotation.SuppressLint

class LogService : Service() {
    private val baseTag = "blinksync"

    private var heartbeatInterval: Long = 0 // 0 means disabled
    private val handler = Handler(Looper.getMainLooper())

    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            if (heartbeatInterval <= 0) return // Safety check

            // 1. Monotonic Clock (Matches 'logcat -v monotonic')
            val mono = System.nanoTime()

            // 2. Boottime Clock (Total age of device, including sleep)
            val boot = SystemClock.elapsedRealtimeNanos()

            // 3. Wall Clock (Unix Epoch)
            val wall = System.currentTimeMillis() * 1_000_000L

            // Consistent formatting makes the Python regex much happier
            Log.w("$baseTag.hb", "mono=$mono boot=$boot wall=$wall")

            handler.postDelayed(this, heartbeatInterval)
        }
    }

    private val syncReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "ee.incubator.blinksync.set_period" -> {
                    val periodStr = intent.getStringExtra("period_ms")
                    val requestedPeriod = periodStr?.toLongOrNull() ?: 0L

                    handler.removeCallbacks(heartbeatRunnable)

                    if (requestedPeriod > 0) {
                        heartbeatInterval = requestedPeriod.coerceAtLeast(10L)
                        handler.post(heartbeatRunnable)
                        Log.w("$baseTag.config", "heartbeat_start ms=$heartbeatInterval")
                    } else {
                        heartbeatInterval = 0
                        Log.w("$baseTag.config", "heartbeat_stop")
                    }
                }

                "ee.incubator.blinksync.stop" -> {
                    Log.w("$baseTag.status", "stopping")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }

                "ee.incubator.blinksync.ping" -> {
                    // 1. MATCH THE LOGCAT DOMAIN
                    // This perfectly aligns with 'logcat -v monotonic'
                    val mono = System.nanoTime()

                    // 2. PROVIDE THE FORENSIC ANCHOR
                    // This gives your PC the exact total uptime (including sleep)
                    val boot = SystemClock.elapsedRealtimeNanos()

                    val wall = System.currentTimeMillis() * 1_000_000L
                    val pcTx = intent.getStringExtra("pc_tx") ?: "0"
                    val seq = intent.getStringExtra("seq") ?: "0"

                    // 3. SEND BOTH
                    Log.w("$baseTag.pong", "seq=$seq tx=$pcTx mono=$mono boot=$boot wall=$wall")
                }
            }
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onCreate() {
        super.onCreate()

        val filter = IntentFilter().apply {
            addAction("ee.incubator.blinksync.ping")
            addAction("ee.incubator.blinksync.stop")
            addAction("ee.incubator.blinksync.set_period")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(syncReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(syncReceiver, filter)
        }

        // REMOVED: handler.post(heartbeatRunnable)
        // The service now stays silent until it receives a set_period broadcast.
        Log.w("$baseTag.status", "initialized_idle")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notification.Builder(this, "ping_channel")
            .setContentTitle("blinksync active")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .build()

        startForeground(1, notification)
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(syncReceiver)
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}