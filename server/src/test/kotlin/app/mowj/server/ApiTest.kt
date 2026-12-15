package app.mowj.server

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ApiTest {

    private fun io.ktor.client.HttpClientConfig<*>.jsonSetup() {
        install(ContentNegotiation) { json() }
    }

    @Test
    fun `health reports ok`() = testApplication {
        application { module() }
        val client = createClient { jsonSetup() }
        val res = client.get("/health")
        assertEquals(HttpStatusCode.OK, res.status)
        val body = res.body<HealthResponse>()
        assertEquals("ok", body.status)
        assertTrue(body.uptimeSeconds >= 0)
    }

    @Test
    fun `servers list is non empty with required fields`() = testApplication {
        application { module() }
        val client = createClient { jsonSetup() }
        val body = client.get("/api/v1/servers").body<ServerListResponse>()
        assertTrue(body.servers.isNotEmpty())
        body.servers.forEach {
            assertTrue(it.id.isNotBlank())
            assertTrue(it.countryCode.length == 2)
            assertTrue(it.latencyMs >= 0)
            assertTrue(it.loadPercent in 0..100)
        }
    }

    @Test
    fun `unknown server returns 404`() = testApplication {
        application { module() }
        val res = client.get("/api/v1/servers/does-not-exist")
        assertEquals(HttpStatusCode.NotFound, res.status)
    }

    @Test
    fun `session creation returns token and tunnel config`() = testApplication {
        application { module() }
        val client = createClient { jsonSetup() }
        val res = client.post("/api/v1/session") {
            contentType(ContentType.Application.Json)
            setBody(SessionRequest("de-fra-1", "test-device", "1.0.0"))
        }
        assertEquals(HttpStatusCode.Created, res.status)
        val s = res.body<SessionResponse>()
        assertTrue(s.token.length >= 32)
        assertEquals("de-fra-1", s.serverId)
        assertNotNull(s.config)
        assertEquals(1380, s.config.mtu)
        assertTrue(s.config.dns.isNotEmpty())
    }

    @Test
    fun `session for offline server returns 404`() = testApplication {
        application { module() }
        val client = createClient { jsonSetup() }
        val res = client.post("/api/v1/session") {
            contentType(ContentType.Application.Json)
            setBody(SessionRequest("sg-sin-1", "test-device", "1.0.0"))
        }
        assertEquals(HttpStatusCode.NotFound, res.status)
    }

    @Test
    fun `empty deviceId is rejected`() = testApplication {
        application { module() }
        val client = createClient { jsonSetup() }
        val res = client.post("/api/v1/session") {
            contentType(ContentType.Application.Json)
            setBody(SessionRequest("de-fra-1", "", "1.0.0"))
        }
        assertEquals(HttpStatusCode.BadRequest, res.status)
    }

    @Test
    fun `traffic report accumulates usage`() = testApplication {
        application { module() }
        val client = createClient { jsonSetup() }
        val session = client.post("/api/v1/session") {
            contentType(ContentType.Application.Json)
            setBody(SessionRequest("nl-ams-1", "dev-traffic", "1.0.0"))
        }.body<SessionResponse>()

        val ack = client.post("/api/v1/traffic") {
            contentType(ContentType.Application.Json)
            setBody(TrafficReport(session.sessionId, 1_000_000, 250_000, 60, 38))
        }.body<TrafficAck>()

        assertTrue(ack.accepted)
        assertEquals(1_250_000, ack.usedTodayBytes)
        assertEquals(Store.DAILY_QUOTA_BYTES, ack.quotaBytes)
    }

    @Test
    fun `traffic for unknown session is 404`() = testApplication {
        application { module() }
        val client = createClient { jsonSetup() }
        val res = client.post("/api/v1/traffic") {
            contentType(ContentType.Application.Json)
            setBody(TrafficReport("bogus", 1, 1, 1, 1))
        }
        assertEquals(HttpStatusCode.NotFound, res.status)
    }
}
