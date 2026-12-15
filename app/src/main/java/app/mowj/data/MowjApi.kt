package app.mowj.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class MowjApi(private val baseUrl: String) {

    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; isLenient = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 12_000
            connectTimeoutMillis = 8_000
            socketTimeoutMillis = 12_000
        }
    }

    suspend fun health(): Health = client.get("$baseUrl/health").body()

    suspend fun servers(): List<ServerNode> =
        client.get("$baseUrl/api/v1/servers").body<ServerListResponse>().servers

    suspend fun createSession(serverId: String, deviceId: String, version: String): SessionResponse {
        val res: HttpResponse = client.post("$baseUrl/api/v1/session") {
            contentType(ContentType.Application.Json)
            setBody(SessionRequest(serverId, deviceId, version))
        }
        if (!res.status.isSuccess()) error("session failed: ${res.status}")
        return res.body()
    }

    suspend fun reportTraffic(r: TrafficReport): TrafficAck =
        client.post("$baseUrl/api/v1/traffic") {
            contentType(ContentType.Application.Json)
            setBody(r)
        }.body()

    suspend fun usage(deviceId: String): UsageResponse =
        client.get("$baseUrl/api/v1/usage") { parameter("deviceId", deviceId) }.body()

    fun close() = client.close()
}
