package app.mowj.config

import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches subscription URLs.
 *
 * Most Persian panels gate their content on the User-Agent: they hand a
 * `subscription-userinfo` header and a base64 body only to clients that
 * identify as v2rayNG / Shadowrocket. We therefore present a v2rayNG
 * UA, and parse the quota header when the panel sends one.
 */
object SubscriptionFetcher {

    private const val UA = "v2rayNG/1.9.16"

    data class FetchResult(
        val body: String,
        val quota: Quota?,
        val title: String
    )

    data class Quota(
        val upload: Long,
        val download: Long,
        val total: Long,
        val expire: Long
    ) {
        val used: Long get() = upload + download
        val percent: Float
            get() = if (total > 0) (used.toFloat() / total * 100f).coerceIn(0f, 100f) else 0f
    }

    fun fetch(url: String, timeoutMs: Int = 20000): Result<FetchResult> = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "identity")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("سرور پاسخ $code داد")
            }
            val body = BufferedReader(conn.inputStream.bufferedReader()).use { it.readText() }
            val quota = parseQuota(conn.getHeaderField("subscription-userinfo"))
            val title = conn.getHeaderField("profile-title")
                ?.removePrefix("base64:")
                ?.let { runCatching { LinkParser.base64Decode(it) }.getOrNull() }
                ?: conn.getHeaderField("profile-web-page-url")
                ?: ""
            FetchResult(body, quota, title)
        } finally {
            conn.disconnect()
        }
    }

    /** `upload=1; download=2; total=3; expire=4` */
    fun parseQuota(header: String?): Quota? {
        if (header.isNullOrBlank()) return null
        val map = header.split(';')
            .mapNotNull { part ->
                val kv = part.trim().split('=', limit = 2)
                if (kv.size == 2) kv[0].trim() to (kv[1].trim().toLongOrNull() ?: 0L) else null
            }
            .toMap()
        if (map.isEmpty()) return null
        return Quota(
            upload = map["upload"] ?: 0L,
            download = map["download"] ?: 0L,
            total = map["total"] ?: 0L,
            expire = map["expire"] ?: 0L
        )
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "۰"
    val units = listOf("بایت", "کیلوبایت", "مگابایت", "گیگابایت", "ترابایت")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) {
        v /= 1024; i++
    }
    val s = if (v >= 100) "%.0f".format(v) else "%.1f".format(v)
    return "$s ${units[i]}"
}
