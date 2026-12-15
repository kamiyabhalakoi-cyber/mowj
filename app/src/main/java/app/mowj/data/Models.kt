package app.mowj.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
    val premium: Boolean = false,
    val online: Boolean = true
)

@Serializable
data class ServerListResponse(
    val updatedAt: Long = 0,
    val servers: List<ServerNode> = emptyList()
)

@Serializable
data class SessionRequest(
    val serverId: String,
    val deviceId: String,
    val clientVersion: String
)

@Serializable
data class TunnelConfig(
    val protocol: String = "wireguard",
    val mtu: Int = 1380,
    val dns: List<String> = emptyList(),
    val keepAliveSeconds: Int = 25,
    val obfuscation: String = "mowj-wave"
)

@Serializable
data class SessionResponse(
    val sessionId: String,
    val serverId: String,
    val token: String,
    val expiresInSeconds: Long,
    val config: TunnelConfig = TunnelConfig()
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
    val usedTodayBytes: Long = 0,
    val quotaBytes: Long = 0,
    val resetAt: Long = 0
)

@Serializable
data class Health(
    val status: String = "unknown",
    val version: String = "-",
    val uptimeSeconds: Long = 0,
    @SerialName("requests") val requests: Long = 0
)
