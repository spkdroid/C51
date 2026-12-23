package com.check.coupon.mock

import java.util.concurrent.atomic.AtomicReference

/** Server behaviours for exercising the app's loading, empty, error and offline-cache paths. */
enum class Scenario(val id: String, val description: String) {
    NORMAL("normal", "Serve all offers immediately"),
    SLOW("slow", "Serve all offers after a 3 second delay"),
    EMPTY("empty", "Serve a batch with no offers"),
    ERROR("error", "Fail with HTTP 500"),
    MALFORMED("malformed", "Return a body that is not valid JSON"),
    ;

    companion object {
        fun fromId(id: String?): Scenario? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/** The active scenario, switchable at runtime while the app is running. */
class ScenarioState(initial: Scenario = Scenario.NORMAL) {
    private val current = AtomicReference(initial)

    var scenario: Scenario
        get() = current.get()
        set(value) = current.set(value)
}
