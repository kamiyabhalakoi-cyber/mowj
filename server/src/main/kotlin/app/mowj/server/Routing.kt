package app.mowj.server

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.time.Instant
import java.time.ZoneOffset

fun Application.configureRouting() {
    routing {
        rateLimit(RateLimitName("api")) {

            get("/") {
                call.respondText(
                    "مَوج — Mowj API v${Store.VERSION}",
                    ContentType.Text.Plain.withCharset(Charsets.UTF_8)
                )
            }

            get("/health") {
                Store.requestCounter.incrementAndGet()
                call.respond(
                    HealthResponse(
                        status = "ok",
                        version = Store.VERSION,
                        uptimeSeconds = (System.currentTimeMillis() - Store.startedAt) / 1000,
                        requests = Store.requestCounter.get()
                    )
                )
            }

            get("/api/v1/servers") {
                Store.requestCounter.incrementAndGet()
                Store.jitterLatency()
                call.respond(ServerListResponse(System.currentTimeMillis(), Store.nodes.toList()))
            }

            get("/api/v1/servers/{id}") {
                val id = call.parameters["id"]
                val node = Store.nodes.firstOrNull { it.id == id }
                if (node == null) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "سرور یافت نشد"))
                } else {
                    Store.requestCounter.incrementAndGet()
                    call.respond(node)
                }
            }

            post("/api/v1/session") {
                val req = call.receive<SessionRequest>()
                if (req.deviceId.isBlank()) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("bad_request", "deviceId لازم است"))
                    return@post
                }
                val s = Store.createSession(req.serverId, req.deviceId)
                if (s == null) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("server_offline", "سرور در دسترس نیست"))
                } else {
                    Store.requestCounter.incrementAndGet()
                    call.respond(HttpStatusCode.Created, s)
                }
            }

            get("/api/v1/session/{id}") {
                val s = Store.session(call.parameters["id"] ?: "")
                if (s == null) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "نشست یافت نشد"))
                } else call.respond(s)
            }

            post("/api/v1/traffic") {
                val r = call.receive<TrafficReport>()
                if (Store.session(r.sessionId) == null) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "نشست یافت نشد"))
                    return@post
                }
                val total = Store.addUsage(r.sessionId, r.bytesDown + r.bytesUp)
                call.respond(
                    TrafficAck(
                        accepted = true,
                        usedTodayBytes = total,
                        quotaBytes = Store.DAILY_QUOTA_BYTES
                    )
                )
            }

            get("/api/v1/usage") {
                val device = call.request.queryParameters["deviceId"] ?: ""
                val endOfDay = Instant.now().atZone(ZoneOffset.UTC)
                    .toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toEpochSecond()
                call.respond(
                    UsageResponse(
                        usedTodayBytes = Store.usedBy(device),
                        quotaBytes = Store.DAILY_QUOTA_BYTES,
                        resetAt = endOfDay
                    )
                )
            }
        }
    }
}
