package app.mowj

import app.mowj.config.LinkParser
import app.mowj.config.XrayConfig
import app.mowj.config.RoutingMode
import org.junit.Test
import java.io.File
import java.util.Base64

/**
 * Dumps the generated Xray configs to disk so the real xray.exe binary can
 * validate them (`xray run -test -c <file>`). Not an assertion test — it
 * exists so the JVM-side generator can be checked by the actual kernel.
 */
class DumpConfigsForXrayTest {

    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())

    @Test
    fun `dump configs`() {
        val out = File("build/xray-dump").apply { mkdirs() }

        val vlessReality = LinkParser.parseLine(
            "vless://11111111-2222-3333-4444-555555555555@1.2.3.4:443" +
                "?type=tcp&security=reality&pbk=LZhlnavuuDmahdaym3SLk8N1ocai5OFEtLU7qlrbozw" +
                "&sid=ab12&fp=chrome&sni=cdn.example.com&flow=xtls-rprx-vision#R"
        )!!

        val vmessWs = LinkParser.parseLine(
            "vmess://" + b64(
                """{"v":"2","ps":"W","add":"cdn.example.com","port":"443",
                   "id":"11111111-2222-3333-4444-555555555555","aid":"0",
                   "net":"ws","host":"cdn.example.com","path":"/ray","tls":"tls",
                   "sni":"cdn.example.com"}"""
            )
        )!!

        val trojanGrpc = LinkParser.parseLine(
            "trojan://pass123@t.example.com:443?type=grpc&serviceName=gun&security=tls&sni=t.example.com#T"
        )!!

        val ss = LinkParser.parseLine(
            "ss://" + b64("aes-256-gcm:pw123") + "@s.example.com:8388#S"
        )!!

        val vlessWs = LinkParser.parseLine(
            "vless://11111111-2222-3333-4444-555555555555@h.example.com:8080" +
                "?type=ws&security=tls&path=%2Fws&host=h.example.com&sni=h.example.com#VW"
        )!!

        listOf(
            "vless-reality" to vlessReality,
            "vmess-ws" to vmessWs,
            "trojan-grpc" to trojanGrpc,
            "shadowsocks" to ss,
            "vless-ws" to vlessWs
        ).forEach { (name, p) ->
            File(out, "$name.json").writeText(XrayConfig.build(p, inboundPort = 10877))
        }

        // routing variants
        File(out, "direct.json").writeText(
            XrayConfig.build(trojanGrpc, inboundPort = 10877, routingMode = RoutingMode.DIRECT)
        )
        File(out, "rule-no-bypass.json").writeText(
            XrayConfig.build(
                trojanGrpc, inboundPort = 10877,
                routingMode = RoutingMode.RULE, bypassPrivate = false
            )
        )

        // the real thing: tun inbound the VpnService hands its fd to
        listOf(
            "tun-global" to Triple(vlessReality, RoutingMode.GLOBAL, true),
            "tun-rule" to Triple(vmessWs, RoutingMode.RULE, true),
            "tun-direct" to Triple(trojanGrpc, RoutingMode.DIRECT, false),
            "tun-ss" to Triple(ss, RoutingMode.GLOBAL, true),
            "tun-vless-ws" to Triple(vlessWs, RoutingMode.RULE, false)
        ).forEach { (name, cfg) ->
            File(out, "$name.json").writeText(
                XrayConfig.buildTun(
                    profile = cfg.first, fd = 3, routingMode = cfg.second,
                    bypassPrivate = cfg.third
                )
            )
        }

        println("dumped ${out.listFiles()?.size} configs to ${out.absolutePath}")
    }
}
