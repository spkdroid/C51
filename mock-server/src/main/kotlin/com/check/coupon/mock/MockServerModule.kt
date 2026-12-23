package com.check.coupon.mock

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.ApplicationRequest
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.event.Level

const val COUPONS_PATH = "/c51/coupons.php"
private const val SLOW_DELAY_MS = 3_000L

@Serializable
data class ApiError(val error: String)

@Serializable
data class ScenarioInfo(val active: String, val available: Map<String, String>)

fun Application.mockServerModule(
    catalog: OfferCatalog = OfferCatalog.load(),
    stores: StoreDirectory = StoreDirectory.load(),
    scenarios: ScenarioState = ScenarioState(),
    imageRenderer: OfferImageRenderer = OfferImageRenderer(),
) {
    install(ContentNegotiation) {
        json(
            Json {
                prettyPrint = true
                // Keeps location-less responses identical to the original API (no null fields).
                explicitNulls = false
            },
        )
    }
    install(CallLogging) {
        level = Level.INFO
    }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Unhandled error", cause)
            call.respondText("Internal mock server error: ${cause.message}", status = HttpStatusCode.InternalServerError)
        }
    }

    routing {
        // The endpoint the app calls: same path and payload shape as the original backend, plus
        // optional ?lat=&lng=&radius_km= to only return offers stocked near that point.
        get(COUPONS_PATH) {
            call.response.header(HttpHeaders.CacheControl, "no-store")
            val area = when (val query = LocationQuery.parse(call.request.queryParameters)) {
                LocationQuery.None -> null
                is LocationQuery.Valid -> query.area
                is LocationQuery.Invalid -> {
                    call.respond(HttpStatusCode.BadRequest, ApiError(query.message))
                    return@get
                }
            }
            fun offers(): CouponBatch {
                val baseUrl = call.request.baseUrl()
                return if (area == null) catalog.withLocalImages(baseUrl) else catalog.nearby(baseUrl, area, stores)
            }

            when (scenarios.scenario) {
                Scenario.NORMAL -> call.respond(offers())
                Scenario.SLOW -> {
                    delay(SLOW_DELAY_MS)
                    call.respond(offers())
                }
                Scenario.EMPTY -> call.respond(catalog.batch.copy(location = area, offers = emptyList()))
                Scenario.ERROR -> call.respondText(
                    """{"error":"Simulated server failure"}""",
                    ContentType.Application.Json,
                    HttpStatusCode.InternalServerError,
                )
                Scenario.MALFORMED -> call.respondText("<html>not json</html>", ContentType.Application.Json)
            }
        }

        get("/images/{file}") {
            val offerId = call.parameters["file"]?.removeSuffix(".png")
            val offer = offerId?.let(catalog::find)
            if (offer == null) {
                call.respond(HttpStatusCode.NotFound)
            } else {
                call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
                call.respondBytes(imageRenderer.render(offer), ContentType.Image.PNG)
            }
        }

        // Not used by the app: handy for picking test locations.
        get("/c51/stores") {
            call.respond(StoreList(stores.stores))
        }

        get("/health") {
            call.respondText("ok")
        }

        route("/_mock/scenario") {
            get {
                call.respond(scenarioInfo(scenarios))
            }
            post("/{id}") {
                val scenario = Scenario.fromId(call.parameters["id"])
                if (scenario == null) {
                    call.respond(HttpStatusCode.BadRequest, scenarioInfo(scenarios))
                } else {
                    scenarios.scenario = scenario
                    call.application.environment.log.info("Scenario switched to '${scenario.id}'")
                    call.respond(scenarioInfo(scenarios))
                }
            }
        }
    }
}

private fun scenarioInfo(scenarios: ScenarioState) = ScenarioInfo(
    active = scenarios.scenario.id,
    available = Scenario.entries.associate { it.id to it.description },
)

/** `scheme://host[:port]` exactly as the client addressed this server. */
private fun ApplicationRequest.baseUrl(): String {
    val host = headers[HttpHeaders.Host] ?: "${origin.serverHost}:${origin.serverPort}"
    return "${origin.scheme}://$host"
}
