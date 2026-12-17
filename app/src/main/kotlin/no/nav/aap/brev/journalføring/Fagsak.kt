package no.nav.aap.brev.journalføring

data class Fagsak(
    val fagsakId: String,
    val fagsaksystem: Fagsaksystem,
)

enum class Fagsaksystem(val kode: String) {
    KELVIN("KELVIN"),
    ARENA("AO01"),
}
