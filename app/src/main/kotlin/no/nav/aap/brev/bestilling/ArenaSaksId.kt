package no.nav.aap.brev.bestilling

import no.nav.aap.brev.kontrakt.Brevtype

@JvmInline
value class ArenaSaksId(val id: String)

fun Brevtype.journalføresPåArenasak(): Boolean = this == Brevtype.VEDTAK_11_12_ARENA
