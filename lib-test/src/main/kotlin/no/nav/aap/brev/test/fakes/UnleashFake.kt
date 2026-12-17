package no.nav.aap.brev.test.fakes

import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import no.nav.aap.brev.unleash.BrevFeature

fun Application.unleashFake() {
    applicationFakeFelles("unleash")
    routing {
        get("/api/client/features") {
            call.respond(
                mapOf(
                    "version" to 1,
                    "features" to BrevFeature.entries.map {
                        mapOf(
                            "name" to it.key(),
                            "enabled" to true,
                            "strategies" to listOf(mapOf("name" to "default")),
                        )
                    },
                )
            )
        }
    }
}
