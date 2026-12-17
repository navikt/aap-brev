package no.nav.aap.brev.innhold

import no.nav.aap.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.brev.bestilling.BrevbestillingRepository
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.miljo.Miljø

class BrevinnholdService(
    private val brevinnholdGateway: BrevinnholdGateway,
    private val brevbestillingRepository: BrevbestillingRepository,
) {
    companion object {
        fun konstruer(connection: DBConnection): BrevinnholdService {
            return BrevinnholdService(
                brevinnholdGateway = BrevSanityProxyGateway(),
                brevbestillingRepository = BrevbestillingRepository.konstruer(connection),
            )
        }
    }

    fun hentOgLagreBrev(referanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hent(referanse)
        val brev = brevinnholdGateway.hentBrev(malBrevtype(bestilling.brevtype), bestilling.språk)

        brevbestillingRepository.oppdaterBrev(bestilling.referanse, brev)
    }

    fun hentOgLagreBrevmal(referanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hent(referanse)
        val brevmal = brevinnholdGateway.hentBrevmal(malBrevtype(bestilling.brevtype), bestilling.språk)

        // Sjekk at vi klarer å deserialisere til `Brevmal`
        brevmal.tilBrevmal()

        brevbestillingRepository.oppdaterBrevmal(bestilling.id, brevmal)
    }

    // Midlertidig: VEDTAK_11_12_ARENA mangler mal i Sanity. Fjernes når malen finnes.
    private fun malBrevtype(brevtype: Brevtype): Brevtype =
        if (brevtype == Brevtype.VEDTAK_11_12_ARENA && !Miljø.erProd()) {
            Brevtype.FORVALTNINGSMELDING_KANT_I_KANT
        } else {
            brevtype
        }
}
