package com.check.coupon.mock

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.nio.file.Path

/**
 * Local stand-in for the decommissioned coupon backend.
 *
 * Usage: `./gradlew :mock-server:run [--args="--port 8080 --scenario normal"]`
 *
 * The Android emulator reaches it at http://10.0.2.2:<port>/ (the emulator's alias for the host's
 * loopback interface); a physical device can use http://localhost:<port>/ after
 * `adb reverse tcp:<port> tcp:<port>`.
 */
fun main(args: Array<String>) {
    System.setProperty("java.awt.headless", "true")
    val options = parseArgs(args)
    val scenarios = ScenarioState(options.scenario)

    println(
        """
        |Coupon mock server
        |  Offers    : http://localhost:${options.port}/c51/coupons.php
        |  Emulator  : http://10.0.2.2:${options.port}/c51/coupons.php
        |  Nearby    : http://localhost:${options.port}/c51/coupons.php?lat=43.6532&lng=-79.3832&radius_km=25
        |  Stores    : http://localhost:${options.port}/c51/stores
        |  Scenario  : ${options.scenario.id}   (change with: curl -X POST http://localhost:${options.port}/_mock/scenario/<${Scenario.entries.joinToString("|") { it.id }}>)
        """.trimMargin(),
    )

    val packshots = if (options.offlineImages) {
        println("  Images    : drawn illustrations only (--offline-images)")
        PackshotSource.None
    } else {
        println("  Images    : product photos cached in ${options.imageCache}")
        CachedRemotePackshots(options.imageCache)
    }

    embeddedServer(Netty, port = options.port, host = options.host) {
        mockServerModule(scenarios = scenarios, imageRenderer = OfferImageRenderer(packshots))
    }.start(wait = true)
}

internal data class Options(
    val host: String,
    val port: Int,
    val scenario: Scenario,
    val offlineImages: Boolean = false,
    val imageCache: Path = defaultImageCache(),
)

/** Outside the repo on purpose: the photos belong to their brands and aren't redistributed. */
internal fun defaultImageCache(): Path = Path.of(System.getProperty("java.io.tmpdir"), "coupon-mock-server", "photos")

internal fun parseArgs(args: Array<String>): Options {
    var host = System.getenv("MOCK_HOST") ?: "0.0.0.0"
    var port = System.getenv("MOCK_PORT")?.toIntOrNull() ?: 8080
    var scenario = Scenario.fromId(System.getenv("MOCK_SCENARIO")) ?: Scenario.NORMAL
    var offlineImages = System.getenv("MOCK_OFFLINE_IMAGES") == "true"
    var imageCache = defaultImageCache()

    val iterator = args.iterator()
    while (iterator.hasNext()) {
        when (val arg = iterator.next()) {
            "--host" -> host = iterator.next()
            "--port" -> port = iterator.next().toInt()
            "--scenario" -> {
                val id = iterator.next()
                scenario = Scenario.fromId(id) ?: error("Unknown scenario '$id'. Use one of ${Scenario.entries.map { it.id }}")
            }
            "--offline-images" -> offlineImages = true
            "--image-cache" -> imageCache = Path.of(iterator.next())
            else -> error(
                "Unknown argument '$arg'. Supported: --host <host> --port <port> --scenario <name> " +
                    "--offline-images --image-cache <dir>",
            )
        }
    }
    return Options(host, port, scenario, offlineImages, imageCache)
}
