package app.mowj.config

import kotlinx.serialization.Serializable
import java.util.Base64

/**
 * A single connection profile the user can add — from a share link, a
 * subscription, a QR code, or a JSON outbound blob.
 *
 * This is the app's own model, deliberately flat so it survives export
 * round-trips; [toXrayOutbound] turns it into a real Xray config.
 */
@Serializable
data class Profile(
    val id: String,
    val name: String,
    val protocol: Protocol,
    val host: String,
    val port: Int,
    /** UUID for vmess/vless, password for trojan/ss/socks. */
    val credential: String,
    val transport: Transport = Transport.TCP,
    val tls: TlsMode = TlsMode.NONE,
    val sni: String = "",
    val path: String = "",
    val hostHeader: String = "",
    val serviceName: String = "",
    val fingerprint: String = "chrome",
    /** for VLESS Reality */
    val publicKey: String = "",
    val shortId: String = "",
    val spiderX: String = "/",
    /** shadowsocks */
    val method: String = "",
    /** vmess only */
    val alterId: Int = 0,
    val security: String = "auto",
    /** flow for VLESS, e.g. xtls-rprx-vision */
    val flow: String = "",
    val remarks: String = "",
    val rawLink: String = "",
    val subscriptionId: String = "",
    val addedAt: Long = 0L
) {
    val endpoint: String get() = "$host:$port"

    val summary: String
        get() = buildString {
            append(protocol.label)
            if (tls != TlsMode.NONE) append(" · ").append(tls.label)
            if (transport != Transport.TCP) append(" · ").append(transport.label)
        }
}

enum class Protocol(val label: String) {
    VLESS("VLESS"),
    VMESS("VMess"),
    TROJAN("Trojan"),
    SHADOWSOCKS("Shadowsocks"),
    SOCKS("SOCKS"),
    HTTP("HTTP");

    companion object {
        fun fromScheme(s: String): Protocol? = when (s.lowercase()) {
            "vless" -> VLESS
            "vmess" -> VMESS
            "trojan" -> TROJAN
            "ss" -> SHADOWSOCKS
            "socks", "socks5" -> SOCKS
            "http" -> HTTP
            else -> null
        }
    }
}

enum class Transport(val label: String) {
    TCP("tcp"),
    WS("ws"),
    GRPC("grpc"),
    HTTP2("h2"),
    QUIC("quic"),
    HTTPUPGRADE("httpupgrade"),
    XHTTP("xhttp");

    companion object {
        fun from(s: String?): Transport = when (s?.lowercase()) {
            "ws", "websocket" -> WS
            "grpc", "gun" -> GRPC
            "h2", "http2" -> HTTP2
            "quic" -> QUIC
            "httpupgrade" -> HTTPUPGRADE
            "xhttp", "splithttp" -> XHTTP
            else -> TCP
        }
    }
}

enum class TlsMode(val label: String) {
    NONE("بدون TLS"),
    TLS("TLS"),
    REALITY("Reality");

    companion object {
        fun from(s: String?): TlsMode = when (s?.lowercase()) {
            "tls" -> TLS
            "reality" -> REALITY
            else -> NONE
        }
    }
}

/** Result of parsing a blob of text that may contain many links. */
data class ParseResult(
    val profiles: List<Profile>,
    val errors: List<String>
)

/**
 * Parses share links. Handles the formats users actually paste:
 *  - vmess://base64(json)
 *  - vless://uuid@host:port?params#name
 *  - trojan://password@host:port?params#name
 *  - ss://base64(method:pass)@host:port#name  AND  ss://base64(all)
 *  - socks:// / http:// user:pass@host:port
 *  - plain base64 subscription blobs (whole text base64-encoded)
 */
object LinkParser {

    fun parseBlob(text: String, subscriptionId: String = ""): ParseResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ParseResult(emptyList(), listOf("متن خالی است"))

        // A subscription is usually one big base64 blob wrapping many links.
        val expanded = decodeIfBase64Blob(trimmed) ?: trimmed

        val lines = expanded.split('\n', '\r')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }

        val out = mutableListOf<Profile>()
        val errs = mutableListOf<String>()
        lines.forEach { line ->
            try {
                parseLine(line, subscriptionId)?.let { out.add(it) }
            } catch (e: Exception) {
                errs.add("${line.take(28)}… → ${e.message ?: "ناشناخته"}")
            }
        }
        return ParseResult(out, errs)
    }

    /** Whole-text base64 (a subscription), else null. */
    fun decodeIfBase64Blob(text: String): String? {
        val compact = text.filterNot { it.isWhitespace() }
        if (compact.length < 24) return null
        // a link already, not a blob
        if (compact.contains("://")) {
            // still allow the case where the blob itself is base64 of links
            if (!looksBase64(compact)) return null
        }
        if (!looksBase64(compact)) return null
        return runCatching {
            val dec = base64Decode(compact)
            if (dec.contains("://")) dec else null
        }.getOrNull()
    }

    private fun looksBase64(s: String): Boolean =
        s.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' || it == '-' || it == '_' }

    fun parseLine(raw: String, subscriptionId: String = ""): Profile? {
        val line = raw.trim()
        val scheme = line.substringBefore("://", "").lowercase()
        return when (scheme) {
            "vmess" -> parseVmess(line, subscriptionId)
            "vless" -> parseVlessOrTrojan(line, Protocol.VLESS, subscriptionId)
            "trojan" -> parseVlessOrTrojan(line, Protocol.TROJAN, subscriptionId)
            "ss" -> parseShadowsocks(line, subscriptionId)
            "socks", "socks5" -> parseSocksHttp(line, Protocol.SOCKS, subscriptionId)
            "http" -> parseSocksHttp(line, Protocol.HTTP, subscriptionId)
            else -> throw IllegalArgumentException("پروتکل پشتیبانی نمی‌شود: $scheme")
        }
    }

    /* ------------------------------ vmess ------------------------------ */

    private fun parseVmess(link: String, subId: String): Profile {
        val body = link.removePrefix("vmess://").substringBefore('#')
        val json = base64Decode(body)
        val o = MiniJson.parse(json)

        val host = o.str("add").ifBlank { throw IllegalArgumentException("آدرس ندارد") }
        val port = o.int("port").takeIf { it > 0 } ?: throw IllegalArgumentException("پورت ندارد")
        val uuid = o.str("id").ifBlank { throw IllegalArgumentException("UUID ندارد") }
        val net = Transport.from(o.str("net"))
        val tls = if (o.str("tls").equals("tls", true)) TlsMode.TLS else TlsMode.NONE
        val name = o.str("ps").ifBlank { link.substringAfter('#', host) }

        return Profile(
            id = newId(),
            name = name.ifBlank { host },
            protocol = Protocol.VMESS,
            host = host,
            port = port,
            credential = uuid,
            transport = net,
            tls = tls,
            sni = o.str("sni").ifBlank { o.str("host") },
            path = o.str("path"),
            hostHeader = o.str("host"),
            serviceName = o.str("path"),
            fingerprint = o.str("fp").ifBlank { "chrome" },
            alterId = o.int("aid"),
            security = o.str("scy").ifBlank { "auto" },
            remarks = remarksOf(link),
            rawLink = link,
            subscriptionId = subId,
            addedAt = System.currentTimeMillis()
        )
    }

    /* --------------------------- vless/trojan -------------------------- */

    private fun parseVlessOrTrojan(
        link: String,
        proto: Protocol,
        subId: String
    ): Profile {
        val afterScheme = link.substringAfter("://")
        val fragment = afterScheme.substringAfter('#', "")
        val bodyNoFrag = afterScheme.substringBefore('#')

        val credential = bodyNoFrag.substringBefore('@').ifBlank {
            throw IllegalArgumentException("اعتبارنامه ندارد")
        }
        val rest = bodyNoFrag.substringAfter('@', "")
        if (rest.isBlank()) throw IllegalArgumentException("میزبان ندارد")

        val hostPort = rest.substringBefore('?').substringBefore('/')
        val host = hostPort.substringBeforeLast(':', "")
        val port = hostPort.substringAfterLast(':', "").toIntOrNull()
            ?: throw IllegalArgumentException("پورت نامعتبر")

        val q = queryOf(rest)

        val security = q["security"] ?: q["tls"] ?: ""
        val tls = when {
            security.equals("reality", true) -> TlsMode.REALITY
            security.equals("tls", true) || security.equals("xtls", true) -> TlsMode.TLS
            security.equals("none", true) -> TlsMode.NONE
            // Trojan runs inside TLS unless the link says otherwise (matches
            // what every v2ray client does with a bare trojan:// link).
            proto == Protocol.TROJAN -> TlsMode.TLS
            else -> TlsMode.NONE
        }
        val transport = Transport.from(q["type"] ?: q["net"])

        return Profile(
            id = newId(),
            name = urlDecode(fragment).ifBlank { host },
            protocol = proto,
            host = host,
            port = port,
            credential = urlDecode(credential),
            transport = transport,
            tls = tls,
            sni = q["sni"].orEmpty().ifBlank { q["peer"].orEmpty() },
            path = urlDecode(q["path"].orEmpty()),
            hostHeader = q["host"].orEmpty().ifBlank { urlDecode(q["host"] ?: "") },
            serviceName = urlDecode(q["serviceName"].orEmpty()),
            fingerprint = q["fp"].orEmpty().ifBlank { "chrome" },
            publicKey = q["pbk"].orEmpty(),
            shortId = q["sid"].orEmpty(),
            spiderX = q["spx"].orEmpty().ifBlank { "/" },
            flow = q["flow"].orEmpty(),
            remarks = remarksOf(link),
            rawLink = link,
            subscriptionId = subId,
            addedAt = System.currentTimeMillis()
        )
    }

    /* ------------------------- shadowsocks ---------------------------- */

    private fun parseShadowsocks(link: String, subId: String): Profile {
        val body = link.removePrefix("ss://")
        val fragment = body.substringAfter('#', "")
        val core = body.substringBefore('#').substringBefore('?')

        // two shapes: ss://base64(method:pass)@host:port   |   ss://base64(method:pass@host:port)
        val (userInfo, hostPort) = if (core.contains('@')) {
            core.substringBefore('@') to core.substringAfter('@')
        } else {
            val decoded = base64Decode(core)
            decoded.substringBefore('@') to decoded.substringAfter('@')
        }

        val creds = if (userInfo.contains(':')) userInfo else base64Decode(userInfo)
        val method = creds.substringBefore(':')
        val password = creds.substringAfter(':', "")

        val host = hostPort.substringBeforeLast(':', "")
        val port = hostPort.substringAfterLast(':', "").toIntOrNull()
            ?: throw IllegalArgumentException("پورت نامعتبر")

        return Profile(
            id = newId(),
            name = urlDecode(fragment).ifBlank { host },
            protocol = Protocol.SHADOWSOCKS,
            host = host,
            port = port,
            credential = password,
            method = method,
            remarks = remarksOf(link),
            rawLink = link,
            subscriptionId = subId,
            addedAt = System.currentTimeMillis()
        )
    }

    /* --------------------------- socks/http ---------------------------- */

    private fun parseSocksHttp(link: String, proto: Protocol, subId: String): Profile {
        val body = link.substringAfter("://")
        val fragment = body.substringAfter('#', "")
        val core = body.substringBefore('#')
        val authority = core.substringBefore('?').substringAfterLast('/')

        val credential = if (authority.contains('@')) authority.substringBefore('@') else ""
        val hostPort = authority.substringAfterLast('@')
        val host = hostPort.substringBeforeLast(':', "")
        val port = hostPort.substringAfterLast(':', "").toIntOrNull()
            ?: throw IllegalArgumentException("پورت نامعتبر")

        return Profile(
            id = newId(),
            name = urlDecode(fragment).ifBlank { host },
            protocol = proto,
            host = host,
            port = port,
            credential = urlDecode(credential),
            remarks = remarksOf(link),
            rawLink = link,
            subscriptionId = subId,
            addedAt = System.currentTimeMillis()
        )
    }

    /* ------------------------------ utils ------------------------------ */

    private fun queryOf(s: String): Map<String, String> {
        val q = s.substringAfter('?', "")
        if (q.isBlank()) return emptyMap()
        return q.split('&').mapNotNull { pair ->
            if (pair.isBlank()) return@mapNotNull null
            val k = pair.substringBefore('=')
            val v = pair.substringAfter('=', "")
            urlDecode(k) to urlDecode(v)
        }.toMap()
    }

    private fun remarksOf(link: String): String =
        urlDecode(link.substringAfter('#', ""))

    fun urlDecode(s: String): String = runCatching {
        java.net.URLDecoder.decode(s, "UTF-8")
    }.getOrDefault(s)

    fun base64Decode(s: String): String {
        val cleaned = s.trim()
            .replace('-', '+')
            .replace('_', '/')
            .replace("\n", "")
            .replace("\r", "")
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            String(Base64.getDecoder().decode(padded), Charsets.UTF_8)
        }.getOrElse {
            // some providers emit URL-safe without padding
            String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
        }
    }

    fun newId(): String =
        java.util.UUID.randomUUID().toString().replace("-", "").take(16)
}

/**
 * Minimal JSON reader for the vmess payload — avoids pulling a full
 * parser into the pure-Kotlin config layer so it stays unit-testable.
 */
object MiniJson {
    fun parse(src: String): Map<String, Any?> {
        var i = 0
        fun ws() { while (i < src.length && src[i].isWhitespace()) i++ }
        fun str(): String {
            val sb = StringBuilder()
            i++ // opening quote
            while (i < src.length && src[i] != '"') {
                if (src[i] == '\\' && i + 1 < src.length) {
                    i++
                    when (src[i]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        'u' -> {
                            val hex = src.substring(i + 1, minOf(i + 5, src.length))
                            sb.append(hex.toInt(16).toChar())
                            i += 4
                        }
                        else -> sb.append(src[i])
                    }
                } else sb.append(src[i])
                i++
            }
            i++ // closing quote
            return sb.toString()
        }
        fun value(): Any? {
            ws()
            if (i >= src.length) return null
            return when (src[i]) {
                '{' -> {
                    val m = mutableMapOf<String, Any?>()
                    i++
                    while (true) {
                        ws()
                        if (i >= src.length || src[i] == '}') { i++; break }
                        if (src[i] == ',') { i++; continue }
                        val k = str()
                        ws(); if (i < src.length && src[i] == ':') i++
                        m[k] = value()
                    }
                    m
                }
                '[' -> {
                    val l = mutableListOf<Any?>()
                    i++
                    while (true) {
                        ws()
                        if (i >= src.length || src[i] == ']') { i++; break }
                        if (src[i] == ',') { i++; continue }
                        l.add(value())
                    }
                    l
                }
                '"' -> str()
                't' -> { i += 4; true }
                'f' -> { i += 5; false }
                'n' -> { i += 4; null }
                else -> {
                    val start = i
                    while (i < src.length && (src[i].isDigit() || src[i] in "-+.eE")) i++
                    src.substring(start, i).toDoubleOrNull() ?: 0.0
                }
            }
        }
        @Suppress("UNCHECKED_CAST")
        return (value() as? Map<String, Any?>) ?: emptyMap()
    }
}

/** Ergonomic accessors for MiniJson output. */
fun Map<String, Any?>.str(key: String): String = when (val v = this[key]) {
    null -> ""
    is String -> v
    is Double -> if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
    else -> v.toString()
}

fun Map<String, Any?>.int(key: String): Int = when (val v = this[key]) {
    is Double -> v.toInt()
    is String -> v.toIntOrNull() ?: 0
    else -> 0
}
