package app.mowj.server

import kotlinx.serialization.Serializable
import java.util.concurrent.atomic.AtomicLong

/* ---------------- DTOs ---------------- */

@Serializable
data class HealthResponse(
    val status: String,
    val version: String,
    val uptimeSeconds: Long,
    val requests: Long
)

@Serializable
data class ServerNode(
    val id: String,
    val country: String,
    val countryCode: String,
    val city: String,
    val host: String,
    val port: Int,
    val latencyMs: Int,
    val loadPercent: Int,
    val premium: Boolean,
    val online: Boolean
)

@Serializable
data class ServerListResponse(
    val updatedAt: Long,
    val servers: List<ServerNode>
)

@Serializable
data class SessionRequest(
    val serverId: String,
    val deviceId: String,
    val clientVersion: String
)

@Serializable
data class SessionResponse(
    val sessionId: String,
    val serverId: String,
    val token: String,
    val expiresInSeconds: Long,
    val config: TunnelConfig
)

@Serializable
data class TunnelConfig(
    val protocol: String,
    val mtu: Int,
    val dns: List<String>,
    val keepAliveSeconds: Int,
    val obfuscation: String
)

@Serializable
data class TrafficReport(
    val sessionId: String,
    val bytesDown: Long,
    val bytesUp: Long,
    val durationSeconds: Long,
    val pingMs: Int
)

@Serializable
data class TrafficAck(
    val accepted: Boolean,
    val usedTodayBytes: Long,
    val quotaBytes: Long
)

@Serializable
data class UsageResponse(
    val usedTodayBytes: Long,
    val quotaBytes: Long,
    val resetAt: Long
)

@Serializable
data class ErrorResponse(val error: String, val message: String)

/* ---------------- In-memory store ---------------- */

object Store {
    const val VERSION = "1.0.0"
    val startedAt: Long = System.currentTimeMillis()
    val requestCounter = AtomicLong(0)
    const val DAILY_QUOTA_BYTES: Long = 10L * 1024 * 1024 * 1024 // 10 GB

    private val latencies = mutableMapOf(
        "de-fra-1" to 24, "nl-ams-1" to 38, "tr-ist-1" to 52,
        "ae-dxb-1" to 96, "us-nyc-1" to 148, "sg-sin-1" to 187
    )

    val nodes: MutableList<ServerNode> = mutableListOf(
        ServerNode("de-fra-1", "آلمان", "DE", "فرانکفورت", "de1.mowj.app", 443, 24, 42, false, true),
        ServerNode("nl-ams-1", "هلند", "NL", "آمستردام", "nl1.mowj.app", 443, 38, 55, false, true),
        ServerNode("tr-ist-1", "ترکیه", "TR", "استانبول", "tr1.mowj.app", 443, 52, 31, false, true),
        ServerNode("ae-dxb-1", "امارات", "AE", "دبی", "ae1.mowj.app", 443, 96, 68, true, true),
        ServerNode("us-nyc-1", "امریکا", "US", "نیویورک", "us1.mowj.app", 443, 148, 24, true, true),
        ServerNode("sg-sin-1", "سنگاپور", "SG", "سنگاپور", "sg1.mowj.app", 443, 187, 79, true, false)
    )

    private val usage = mutableMapOf<String, Long>()
    private val sessions = mutableMapOf<String, SessionResponse>()

    fun jitterLatency() {
        val rnd = java.util.Random()
        nodes.replaceAll { n ->
            val base = latencies[n.id] ?: n.latencyMs
            val j = (base + rnd.nextInt(13) - 6).coerceAtLeast(6)
            n.copy(latencyMs = j, loadPercent = (n.loadPercent + rnd.nextInt(11) - 5).coerceIn(5, 98))
        }
    }

    fun createSession(serverId: String, deviceId: String): SessionResponse? {
        val node = nodes.firstOrNull { it.id == serverId && it.online } ?: return null
        val id = "sess_" + java.util.UUID.randomUUID().toString().replace("-", "").take(20)
        val token = java.util.UUID.randomUUID().toString().replace("-", "") +
            java.util.UUID.randomUUID().toString().replace("-", "").take(16)
        val s = SessionResponse(
            sessionId = id,
            serverId = node.id,
            token = token,
            expiresInSeconds = 86_400,
            config = TunnelConfig(
                protocol = "wireguard",
                mtu = 1380,
                dns = listOf("1.1.1.1", "9.9.9.9"),
                keepAliveSeconds = 25,
                obfuscation = "mowj-wave"
            )
        )
        sessions[id] = s
        return s
    }

    fun session(id: String): SessionResponse? = sessions[id]

    fun addUsage(deviceId: String, bytes: Long): Long =
        usage.merge(deviceId, bytes) { a, b -> a + b } ?: bytes

    fun usedBy(deviceId: String): Long = usage[deviceId] ?: 0L
}
