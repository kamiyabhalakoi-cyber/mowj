package app.mowj

import app.mowj.config.LinkParser
import app.mowj.config.Protocol
import app.mowj.config.SubscriptionFetcher
import app.mowj.config.TlsMode
import app.mowj.config.Transport
import app.mowj.config.XrayConfig
import app.mowj.config.formatBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/**
 * JVM tests for the share-link parser and the Xray config builder.
 * These are the parts that decide whether a pasted subscription works,
 * so they get real fixtures rather than mocks.
 */
class LinkParserTest {

    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())

    /* ------------------------------ vmess ------------------------------ */

    @Test
    fun `parses vmess websocket tls`() {
        val payload = """
            {"v":"2","ps":"موج-۱","add":"cdn.example.com","port":"8443",
             "id":"aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee","aid":"0",
             "net":"ws","type":"none","host":"cdn.example.com",
             "path":"/ray","tls":"tls","sni":"cdn.example.com"}
        """.trimIndent()
        val link = "vmess://" + b64(payload)

        val p = LinkParser.parseLine(link)
        assertNotNull(p)
        p!!
        assertEquals(Protocol.VMESS, p.protocol)
        assertEquals("cdn.example.com", p.host)
        assertEquals(8443, p.port)
        assertEquals("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", p.credential)
        assertEquals(Transport.WS, p.transport)
        assertEquals(TlsMode.TLS, p.tls)
        assertEquals("/ray", p.path)
        assertEquals("موج-۱", p.name)
    }

    @Test
    fun `parses vmess without tls`() {
        val payload = """{"v":"2","ps":"plain","add":"1.2.3.4","port":"10086",
            "id":"11111111-2222-3333-4444-555555555555","aid":"0","net":"tcp","tls":""}"""
        val p = LinkParser.parseLine("vmess://" + b64(payload))!!
        assertEquals(TlsMode.NONE, p.tls)
        assertEquals(Transport.TCP, p.transport)
    }

    /* ------------------------------ vless ------------------------------ */

    @Test
    fun `parses vless reality with all extras`() {
        val link = "vless://11111111-2222-3333-4444-555555555555@1.2.3.4:443" +
            "?type=tcp&security=reality&pbk=PUBKEY123&sid=ab12&fp=chrome" +
            "&sni=cdn.example.com&flow=xtls-rprx-vision&spx=%2F#نود%20من"

        val p = LinkParser.parseLine(link)!!
        assertEquals(Protocol.VLESS, p.protocol)
        assertEquals(TlsMode.REALITY, p.tls)
        assertEquals("PUBKEY123", p.publicKey)
        assertEquals("ab12", p.shortId)
        assertEquals("cdn.example.com", p.sni)
        assertEquals("xtls-rprx-vision", p.flow)
        assertEquals("/", p.spiderX)
        assertEquals("نود من", p.name)   // percent-decoded
    }

    @Test
    fun `parses vless ws with host header`() {
        val link = "vless://uuid-x@host.com:8080?type=ws&security=tls" +
            "&path=%2Fws&host=cdn.host.com&sni=cdn.host.com"
        val p = LinkParser.parseLine(link)!!
        assertEquals(Transport.WS, p.transport)
        assertEquals("/ws", p.path)
        assertEquals("cdn.host.com", p.hostHeader)
        assertEquals(8080, p.port)
    }

    @Test
    fun `parses vless grpc`() {
        val link = "vless://uuid-x@h.com:443?type=grpc&serviceName=gun&security=tls"
        val p = LinkParser.parseLine(link)!!
        assertEquals(Transport.GRPC, p.transport)
        assertEquals("gun", p.serviceName)
    }

    /* ------------------------------ trojan ----------------------------- */

    @Test
    fun `parses trojan`() {
        val link = "trojan://secret@t.example.com:443?type=ws&path=%2Ftj&sni=t.example.com#Trojan"
        val p = LinkParser.parseLine(link)!!
        assertEquals(Protocol.TROJAN, p.protocol)
        assertEquals("secret", p.credential)
        assertEquals(TlsMode.TLS, p.tls)   // trojan implies tls in most panels
        assertEquals("Trojan", p.name)
    }

    /* --------------------------- shadowsocks --------------------------- */

    @Test
    fun `parses shadowsocks with base64 userinfo`() {
        val userinfo = b64("aes-256-gcm:pass123")
        val p = LinkParser.parseLine("ss://$userinfo@ss.example.com:8388#SS")!!
        assertEquals(Protocol.SHADOWSOCKS, p.protocol)
        assertEquals("aes-256-gcm", p.method)
        assertEquals("pass123", p.credential)
        assertEquals(8388, p.port)
    }

    @Test
    fun `parses shadowsocks fully base64 encoded`() {
        val all = b64("chacha20-ietf-poly1305:pw@1.2.3.4:9999")
        val p = LinkParser.parseLine("ss://$all#Full")!!
        assertEquals("chacha20-ietf-poly1305", p.method)
        assertEquals("pw", p.credential)
        assertEquals("1.2.3.4", p.host)
        assertEquals(9999, p.port)
    }

    /* --------------------------- subscriptions ------------------------- */

    @Test
    fun `parses a base64 subscription blob with many links`() {
        val raw = """
            vless://a@h1.com:443?type=tcp&security=tls#A
            vmess://${b64("""{"add":"h2.com","port":"80","id":"u2","net":"ws","ps":"B"}""")}
            trojan://pw@h3.com:443#C
        """.trimIndent()
        val blob = b64(raw)

        val res = LinkParser.parseBlob(blob)
        assertEquals(3, res.profiles.size)
        assertEquals(0, res.errors.size)
        assertEquals(listOf("A", "B", "C"), res.profiles.map { it.name })
    }

    @Test
    fun `plain multi line text is not treated as base64`() {
        val text = "vless://a@h1.com:443#A\ntrojan://p@h2.com:443#B"
        val res = LinkParser.parseBlob(text)
        assertEquals(2, res.profiles.size)
    }

    @Test
    fun `bad line reports an error but keeps good ones`() {
        val res = LinkParser.parseBlob(
            "vless://a@h1.com:443#A\nftp://nope\nvmess://notbase64json"
        )
        assertEquals(1, res.profiles.size)
        assertTrue(res.errors.isNotEmpty())
    }

    @Test
    fun `empty input is rejected`() {
        val res = LinkParser.parseBlob("   ")
        assertEquals(0, res.profiles.size)
        assertTrue(res.errors.isNotEmpty())
    }

    /* --------------------------- quota header -------------------------- */

    @Test
    fun `parses subscription-userinfo quota header`() {
        val q = SubscriptionFetcher.parseQuota("upload=100; download=200; total=1000; expire=1700000000")
        assertNotNull(q)
        q!!
        assertEquals(100L, q.upload)
        assertEquals(200L, q.download)
        assertEquals(300L, q.used)
        assertEquals(30f, q.percent, 0.01f)
    }

    @Test
    fun `missing quota header is null`() {
        assertNull(SubscriptionFetcher.parseQuota(null))
        assertNull(SubscriptionFetcher.parseQuota(""))
    }

    /* ---------------------------- formatting --------------------------- */

    @Test
    fun `formats bytes into persian units`() {
        assertTrue(formatBytes(0).contains("۰"))
        assertTrue(formatBytes(1024).contains("کیلوبایت"))
        assertTrue(formatBytes(1024L * 1024 * 1024).contains("گیگابایت"))
    }

    /* --------------------------- xray config --------------------------- */

    @Test
    fun `xray config contains tun-agnostic socks inbound and routing`() {
        val p = LinkParser.parseLine(
            "vless://u@h.com:443?type=tcp&security=reality&pbk=PK&sid=aa&sni=s.com&flow=xtls-rprx-vision#N"
        )!!
        val json = XrayConfig.build(p, inboundPort = 10809)

        assertTrue(json.contains("\"protocol\":\"socks\""))
        assertTrue(json.contains("\"port\":10809"))
        assertTrue(json.contains("\"protocol\":\"vless\""))
        assertTrue(json.contains("\"security\":\"reality\""))
        assertTrue(json.contains("\"publicKey\":\"PK\""))
        assertTrue(json.contains("\"flow\":\"xtls-rprx-vision\""))
        assertTrue(json.contains("geoip:ir"))
        assertTrue(json.contains("\"queryStrategy\":\"UseIP\""))
    }

    @Test
    fun `xray config for shadowsocks carries method and password`() {
        val p = LinkParser.parseLine(
            "ss://" + b64("aes-256-gcm:pw") + "@s.com:8388#S"
        )!!
        val json = XrayConfig.build(p)
        assertTrue(json.contains("\"protocol\":\"shadowsocks\""))
        assertTrue(json.contains("\"method\":\"aes-256-gcm\""))
        assertTrue(json.contains("\"password\":\"pw\""))
    }

    @Test
    fun `xray config for vmess ws emits wsSettings with host header`() {
        val payload = """{"add":"c.com","port":"443","id":"uu","net":"ws","path":"/p",
            "host":"c.com","tls":"tls","ps":"x"}"""
        val p = LinkParser.parseLine("vmess://" + b64(payload))!!
        val json = XrayConfig.build(p)
        assertTrue(json.contains("\"wsSettings\""))
        assertTrue(json.contains("\"path\":\"/p\""))
        assertTrue(json.contains("\"Host\":\"c.com\""))
    }

    @Test
    fun `direct routing mode bypasses everything`() {
        val p = LinkParser.parseLine("trojan://pw@h.com:443#T")!!
        val json = XrayConfig.build(p, routingMode = app.mowj.config.RoutingMode.DIRECT)
        assertTrue(json.contains("\"outboundTag\":\"direct\""))
    }

    /* ------------------------------ utils ------------------------------ */

    @Test
    fun `base64 decode tolerates url safe and missing padding`() {
        val s = Base64.getUrlEncoder().withoutPadding().encodeToString("hello world".toByteArray())
        assertEquals("hello world", LinkParser.base64Decode(s))
    }

    @Test
    fun `endpoint renders host and port`() {
        val p = LinkParser.parseLine("trojan://x@my.host:8443#T")!!
        assertEquals("my.host:8443", p.endpoint)
        assertTrue(p.summary.contains("Trojan"))
    }
}
