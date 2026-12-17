package no.nav.aap.brev.kontrakt

import java.time.LocalDateTime
import java.util.UUID

public data class BrevbestillingResponse(
    val referanse: UUID,
    val brev: Brev?,
    val brevmal: String?,
    val brevdata: BrevdataDto?,
    val opprettet: LocalDateTime,
    val oppdatert: LocalDateTime,
    val behandlingReferanse: UUID,
    val brevtype: Brevtype,
    val språk: Språk,
    val status: Status,
    val mottaker: MottakerDto? = null,
    val kopimottaker: MottakerDto? = null,
)

public data class ForenkletBrevbestillingResponse(
    val referanse: UUID,
    val opprettet: LocalDateTime,
    val brevtype: Brevtype,
    val status: Status,
)
