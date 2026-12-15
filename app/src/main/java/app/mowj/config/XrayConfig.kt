package app.mowj.config

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Builds a complete Xray JSON config from a [Profile].
 *
 * The shape is what Xray expects today (v1.8+ / 25.x): a `log`, a single
 * `inbounds` socks entry the VpnService forwards into, and an `outbounds`
 * entry carrying the user's protocol settings.
 *
 * [inboundPort] is the local socks port xray listens on; the VpnService
 * tunnel loopback into it.
 */
object XrayConfig {

    fun build(
        profile: Profile,
        inboundPort: Int = 10808,
        dnsServers: List<String> = listOf("1.1.1.1", "8.8.8.8"),
        routingMode: RoutingMode = RoutingMode.GLOBAL,
        bypassPrivate: Boolean = true
    ): String {
        val root = buildJsonObject {
            putJsonObject("log") {
                put("loglevel", "warning")
            }

            putJsonArray("inbounds") {
                add(buildJsonObject {
                    put("tag", "socks-in")
                    put("port", inboundPort)
                    put("listen", "127.0.0.1")
                    put("protocol", "socks")
                    putJsonObject("settings") {
                        put("auth", "noauth")
                        put("udp", true)
                        put("address", "127.0.0.1")
                    }
                    putJsonObject("sniffing") {
                        put("enabled", true)
                        putJsonArray("destOverride") { add("http"); add("tls"); add("quic") }
                        put("routeOnly", false)
                    }
                })
            }

            putJsonArray("outbounds") {
                add(outbound(profile))
                add(buildJsonObject {
                    put("tag", "direct")
                    put("protocol", "freedom")
                    putJsonObject("settings") {
                        // Xray 25+: domainStrategy moved under sockopt
                        putJsonObject("sockopt") { put("domainStrategy", "UseIP") }
                    }
                })
                add(buildJsonObject {
                    put("tag", "block")
                    put("protocol", "blackhole")
                    putJsonObject("settings") {}
                })
            }

            // routing rules — this is what makes "رد شدن تانل" (bypass) work
            putJsonObject("routing") {
                put("domainStrategy", "IPIfNonMatch")
                putJsonArray("rules") {
                    if (bypassPrivate) {
                        add(buildJsonObject {
                            put("type", "field")
                            put("outboundTag", "direct")
                            putJsonArray("domain") {
                                add("domain:ir")
                                add("geosite:private")
                                add("geosite:category-ir")
                            }
                            putJsonArray("ip") {
                                add("geoip:private")
                                add("geoip:ir")
                            }
                        })
                    }
                    when (routingMode) {
                        RoutingMode.GLOBAL -> {
                            // everything not matched above goes out through proxy
                        }
                        RoutingMode.RULE -> {
                            add(buildJsonObject {
                                put("type", "field")
                                put("outboundTag", "block")
                                putJsonArray("domain") {
                                    add("geosite:category-ads-all")
                                }
                            })
                        }
                        RoutingMode.DIRECT -> {
                            add(buildJsonObject {
                                put("type", "field")
                                put("network", "tcp,udp")
                                put("outboundTag", "direct")
                            })
                        }
                    }
                }
            }

            putJsonObject("dns") {
                putJsonArray("servers") {
                    dnsServers.forEach { add(it) }
                }
                put("queryStrategy", "UseIP")
            }
        }
        return root.toString()
    }

    /**
     * Full config for the Android VpnService: a native Xray `tun` inbound
     * instead of socks. Xray takes the file descriptor from the `xray.tun.fd`
     * env key (as a *string*) and runs its own TCP/IP stack on it, so no
     * tun2socks loop is needed in Kotlin.
     *
     * Kept here rather than inside the Service so it can be validated against
     * the real xray binary on the JVM.
     */
    fun buildTun(
        profile: Profile,
        fd: Int,
        routingMode: RoutingMode = RoutingMode.GLOBAL,
        bypassPrivate: Boolean = true,
        dnsServers: List<String> = listOf("1.1.1.1", "8.8.8.8"),
        mtu: Int = 1500
    ): String = buildJsonObject {
        putJsonObject("log") { put("loglevel", "warning") }
        putJsonObject("env") { put("xray.tun.fd", fd.toString()) }

        putJsonArray("inbounds") {
            add(buildJsonObject {
                put("tag", "tun-in")
                put("protocol", "tun")
                put("port", 0)
                putJsonObject("settings") { put("mtu", mtu) }
                putJsonObject("sniffing") {
                    put("enabled", true)
                    putJsonArray("destOverride") {
                        add("http"); add("tls"); add("quic")
                    }
                }
            })
        }

        putJsonArray("outbounds") {
            add(outbound(profile))
            add(buildJsonObject {
                put("tag", "direct")
                put("protocol", "freedom")
                putJsonObject("settings") {
                    put("domainStrategy", "UseIP")
                    // never let the tunnel's own uplink loop back in
                    putJsonObject("sockopt") { put("domainStrategy", "UseIP") }
                }
            })
            add(buildJsonObject {
                put("tag", "block")
                put("protocol", "blackhole")
                putJsonObject("settings") {}
            })
        }

        putJsonObject("routing") {
            put("domainStrategy", "IPIfNonMatch")
            putJsonArray("rules") {
                if (bypassPrivate) {
                    add(buildJsonObject {
                        put("type", "field")
                        put("outboundTag", "direct")
                        putJsonArray("domain") {
                            add("domain:ir"); add("geosite:category-ir"); add("geosite:private")
                        }
                        putJsonArray("ip") { add("geoip:private"); add("geoip:ir") }
                    })
                }
                when (routingMode) {
                    RoutingMode.RULE -> add(buildJsonObject {
                        put("type", "field")
                        put("outboundTag", "block")
                        putJsonArray("domain") { add("geosite:category-ads-all") }
                    })
                    RoutingMode.DIRECT -> add(buildJsonObject {
                        put("type", "field")
                        put("network", "tcp,udp")
                        put("outboundTag", "direct")
                    })
                    RoutingMode.GLOBAL -> Unit
                }
            }
        }

        putJsonObject("dns") {
            putJsonArray("servers") { dnsServers.forEach { add(it) } }
            put("queryStrategy", "UseIP")
        }
    }.toString()

    /** The protocol-specific outbound for one profile. */
    fun outbound(p: Profile): JsonObject = buildJsonObject {
        put("tag", "proxy")
        when (p.protocol) {
            Protocol.VMESS -> {
                put("protocol", "vmess")
                putJsonObject("settings") {
                    putJsonArray("vnext") {
                        add(buildJsonObject {
                            put("address", p.host)
                            put("port", p.port)
                            putJsonArray("users") {
                                add(buildJsonObject {
                                    put("id", p.credential)
                                    put("alterId", p.alterId)
                                    put("security", p.security.ifBlank { "auto" })
                                })
                            }
                        })
                    }
                }
                put("streamSettings", streamSettings(p))
            }

            Protocol.VLESS -> {
                put("protocol", "vless")
                putJsonObject("settings") {
                    putJsonArray("vnext") {
                        add(buildJsonObject {
                            put("address", p.host)
                            put("port", p.port)
                            putJsonArray("users") {
                                add(buildJsonObject {
                                    put("id", p.credential)
                                    put("encryption", "none")
                                    if (p.flow.isNotBlank()) put("flow", p.flow)
                                })
                            }
                        })
                    }
                }
                put("streamSettings", streamSettings(p))
            }

            Protocol.TROJAN -> {
                put("protocol", "trojan")
                putJsonObject("settings") {
                    putJsonArray("servers") {
                        add(buildJsonObject {
                            put("address", p.host)
                            put("port", p.port)
                            put("password", p.credential)
                        })
                    }
                }
                put("streamSettings", streamSettings(p))
            }

            Protocol.SHADOWSOCKS -> {
                put("protocol", "shadowsocks")
                putJsonObject("settings") {
                    putJsonArray("servers") {
                        add(buildJsonObject {
                            put("address", p.host)
                            put("port", p.port)
                            put("method", p.method.ifBlank { "aes-256-gcm" })
                            put("password", p.credential)
                            put("uot", true)
                        })
                    }
                }
                put("streamSettings", streamSettings(p))
            }

            Protocol.SOCKS, Protocol.HTTP -> {
                put("protocol", if (p.protocol == Protocol.SOCKS) "socks" else "http")
                putJsonObject("settings") {
                    putJsonArray("servers") {
                        add(buildJsonObject {
                            put("address", p.host)
                            put("port", p.port)
                            if (p.credential.isNotBlank()) {
                                val u = p.credential.substringBefore(':')
                                val pw = p.credential.substringAfter(':', "")
                                putJsonArray("users") {
                                    add(buildJsonObject {
                                        put("user", u)
                                        put("pass", pw)
                                    })
                                }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun streamSettings(p: Profile): JsonObject = buildJsonObject {
        put("network", p.transport.label)

        if (p.tls != TlsMode.NONE) {
            put("security", if (p.tls == TlsMode.REALITY) "reality" else "tls")
            putJsonObject("tlsSettings") {
                val serverName = p.sni.ifBlank { p.host }
                put("serverName", serverName)
                putJsonArray("alpn") { add("h2"); add("http/1.1") }
                put("allowInsecure", false)
                if (p.fingerprint.isNotBlank()) put("fingerprint", p.fingerprint)
            }
            if (p.tls == TlsMode.REALITY) {
                putJsonObject("realitySettings") {
                    put("serverName", p.sni.ifBlank { p.host })
                    put("fingerprint", p.fingerprint.ifBlank { "chrome" })
                    put("publicKey", p.publicKey)
                    put("shortId", p.shortId)
                    put("spiderX", p.spiderX.ifBlank { "/" })
                }
            }
        }

        when (p.transport) {
            Transport.WS -> putJsonObject("wsSettings") {
                put("path", p.path.ifBlank { "/" })
                if (p.hostHeader.isNotBlank()) {
                    putJsonObject("headers") { put("Host", p.hostHeader) }
                }
            }
            Transport.GRPC -> putJsonObject("grpcSettings") {
                put("serviceName", p.serviceName.ifBlank { p.path })
                put("multiMode", false)
            }
            Transport.HTTP2 -> putJsonObject("httpSettings") {
                put("path", p.path.ifBlank { "/" })
                if (p.hostHeader.isNotBlank()) {
                    putJsonArray("host") { add(p.hostHeader) }
                }
            }
            Transport.HTTPUPGRADE -> putJsonObject("httpupgradeSettings") {
                put("path", p.path.ifBlank { "/" })
                if (p.hostHeader.isNotBlank()) put("host", p.hostHeader)
            }
            Transport.XHTTP -> putJsonObject("xhttpSettings") {
                put("path", p.path.ifBlank { "/" })
                if (p.hostHeader.isNotBlank()) put("host", p.hostHeader)
            }
            Transport.QUIC -> putJsonObject("quicSettings") {
                put("security", "none")
                put("key", "")
                putJsonObject("header") { put("type", "none") }
            }
            Transport.TCP -> Unit
        }

        if (p.transport == Transport.TCP && p.hostHeader.isNotBlank()) {
            // TCP with an HTTP header mask
            putJsonObject("tcpSettings") {
                putJsonObject("header") {
                    put("type", "http")
                    putJsonObject("request") {
                        putJsonObject("headers") {
                            putJsonArray("Host") { add(p.hostHeader) }
                        }
                        putJsonArray("path") { add(p.path.ifBlank { "/" }) }
                    }
                }
            }
        }
    }
}

enum class RoutingMode(val label: String) {
    GLOBAL("همه از تانل"),
    RULE("قانون‌مند (تبلیغات بلاک)"),
    DIRECT("همه مستقیم");
}

private fun kotlinx.serialization.json.JsonObjectBuilder.put(
    key: String,
    value: String
) { put(key, kotlinx.serialization.json.JsonPrimitive(value)) }

private fun kotlinx.serialization.json.JsonObjectBuilder.put(
    key: String,
    value: Int
) { put(key, kotlinx.serialization.json.JsonPrimitive(value)) }

private fun kotlinx.serialization.json.JsonObjectBuilder.put(
    key: String,
    value: Boolean
) { put(key, kotlinx.serialization.json.JsonPrimitive(value)) }
