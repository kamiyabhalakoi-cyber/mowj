package app.mowj.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import app.mowj.MainActivity
import app.mowj.R
import app.mowj.config.ProfileStore
import app.mowj.config.RoutingMode
import app.mowj.config.XrayConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import libXray.LibXray

/**
 * Runs the real Xray-core inside Android's VpnService.
 *
 * Xray-core (25.x+) has its own native `tun` inbound: it takes the VpnService
 * file descriptor through the `xray.tun.fd` env key and then runs its own
 * TCP/IP stack, proxying layer-3 traffic straight into the outbound. That
 * means no user-space tun2socks hop and no per-packet Kotlin loop.
 *
 * We must hand libXray the *raw* fd as a string; Xray dups it internally.
 */
class MowjVpnService : VpnService() {

    companion object {
        const val TAG = "MowjVpn"
        const val ACTION_START = "app.mowj.START"
        const val ACTION_STOP = "app.mowj.STOP"
        const val CHANNEL_ID = "mowj_vpn"
        const val NOTIF_ID = 4211

        @Volatile var running: Boolean = false
            private set
        @Volatile var lastError: String = ""
            private set
        /** stats surfaced to the UI */
        @Volatile var rxBytes: Long = 0L
        @Volatile var txBytes: Long = 0L
        @Volatile var pingMs: Int = 0
        @Volatile var connectedSince: Long = 0L
    }

    private var tun: ParcelFileDescriptor? = null
    private var activeProfile: app.mowj.config.Profile? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var statsJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                return START_NOT_STICKY
            }
            else -> startTunnel()
        }
        return START_STICKY
    }

    private fun startTunnel() {
        if (running) return
        val store = ProfileStore(this)
        val data = store.load()
        val profile = store.active()
        if (profile == null) {
            lastError = "هیچ کانفیگی انتخاب نشده"
            stopSelf()
            return
        }

        startForeground(NOTIF_ID, buildNotification("در حال اتصال…"))

        try {
            // ---- 1. build the tun interface ----
            val builder = Builder()
                .setSession("Mowj")
                .setMtu(1500)
                .addAddress("10.10.10.2", 32)
                .addRoute("0.0.0.0", 0)
                .addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
                .addRoute("::", 0)
                .addDnsServer("1.1.1.1")
                .addDnsServer("8.8.8.8")

            // Xray must not route its own uplink back into the tunnel
            builder.addDisallowedApplication(packageName)

            // split tunnel: apps the user excluded bypass the VPN entirely
            data.perAppBypass.forEach { pkg ->
                runCatching { builder.addDisallowedApplication(pkg) }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }

            val pfd = builder.establish() ?: throw IllegalStateException("ساخت رابط VPN ناموفق بود")
            tun = pfd

            // ---- 2. build the Xray config with the tun inbound ----
            val routingMode = runCatching { RoutingMode.valueOf(data.routingMode) }
                .getOrDefault(RoutingMode.GLOBAL)

            val json = XrayConfig.buildTun(
                profile = profile,
                fd = pfd.fd,
                routingMode = routingMode,
                bypassPrivate = data.bypassPrivate,
                dnsServers = data.dnsServers
            )

            // ---- 3. start Xray ----
            val req = """
                {"apiVersion":3,"method":"runXray","payload":{"xrayJson":${quote(json)}}}
            """.trimIndent()

            val resp = LibXray.invoke(req)
            if (!resp.contains("\"success\":true")) {
                throw IllegalStateException(extractError(resp))
            }

            activeProfile = profile
            running = true
            connectedSince = System.currentTimeMillis()
            lastError = ""
            updateNotification("متصل — ${profile.name}")
            startStats()
        } catch (t: Throwable) {
            Log.e(TAG, "start failed", t)
            lastError = t.message ?: t.toString()
            running = false
            cleanup()
            stopSelf()
        }
    }

    private fun startStats() {
        statsJob?.cancel()
        val uid = applicationInfo.uid
        val host = activeProfile?.host
        val port = activeProfile?.port ?: 0
        statsJob = scope.launch {
            while (running) {
                runCatching {
                    // Real counters for every socket the tunnel carries, read
                    // from the kernel — not a guess.
                    rxBytes = TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
                    txBytes = TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
                }
                runCatching {
                    if (!host.isNullOrBlank() && port in 1..65535) {
                        val t0 = System.nanoTime()
                        val ok = java.net.Socket().use { s ->
                            s.connect(java.net.InetSocketAddress(host, port), 1500)
                            true
                        }
                        if (ok) {
                            pingMs = ((System.nanoTime() - t0) / 1_000_000).toInt()
                        }
                    }
                }
                runCatching {
                    val st = LibXray.invoke(
                        """{"apiVersion":3,"method":"getXrayState","payload":{}}"""
                    )
                    if (!st.contains("\"running\":true")) {
                        running = false
                        updateNotification("اتصال قطع شد")
                    }
                }
                delay(2000)
            }
        }
    }

    private fun stopTunnel() {
        if (running) {
            runCatching {
                LibXray.invoke("""{"apiVersion":3,"method":"stopXray","payload":{}}""")
            }
        }
        running = false
        connectedSince = 0L
        statsJob?.cancel()
        cleanup()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanup() {
        runCatching { tun?.close() }
        tun = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (running) {
            runCatching {
                LibXray.invoke("""{"apiVersion":3,"method":"stopXray","payload":{}}""")
            }
        }
        running = false
        statsJob?.cancel()
        scope.cancel()
        cleanup()
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    /* ----------------------------- helpers ----------------------------- */

    private fun quote(s: String): String = buildString {
        append('"')
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }
        append('"')
    }

    /** libXray returns {"success":false,"error":"...","data":null} */
    private fun extractError(resp: String): String {
        val m = Regex("\"error\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(resp)
        return m?.groupValues?.get(1)?.replace("\\\"", "\"")?.ifBlank { null }
            ?: "راه‌اندازی Xray ناموفق بود"
    }

    private fun channel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "اتصال مَوج", NotificationManager.IMPORTANCE_LOW)
                        .apply { setShowBadge(false) }
                )
            }
        }
        return CHANNEL_ID
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, MowjVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, channel())
        else
            @Suppress("DEPRECATION") Notification.Builder(this)

        return b.setContentTitle("مَوج")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_mowj)
            .setContentIntent(open)
            .addAction(0, "قطع", stop)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        runCatching {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIF_ID, buildNotification(text))
        }
    }
}
