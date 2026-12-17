package no.nav.aap.brev.journalføring

import no.nav.aap.brev.bestilling.Brevbestilling
import no.nav.aap.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.brev.bestilling.BrevbestillingRepository
import no.nav.aap.brev.bestilling.JournalpostRepository
import no.nav.aap.brev.bestilling.Mottaker
import no.nav.aap.brev.bestilling.MottakerRepository
import no.nav.aap.brev.bestilling.Pdf
import no.nav.aap.brev.bestilling.PdfService
import no.nav.aap.brev.bestilling.Personinfo
import no.nav.aap.brev.bestilling.PersoninfoGateway
import no.nav.aap.brev.bestilling.journalføresPåArenasak
import no.nav.aap.brev.journalføring.JournalføringData.MottakerType
import no.nav.aap.brev.person.PdlGateway
import no.nav.aap.komponenter.dbconnect.DBConnection

class JournalføringService(
    private val pdfService: PdfService,
    private val brevbestillingRepository: BrevbestillingRepository,
    private val personinfoGateway: PersoninfoGateway,
    private val journalføringGateway: JournalføringGateway,
    private val journalpostRepository: JournalpostRepository,
    private val mottakerRepository: MottakerRepository,
) {

    companion object {
        fun konstruer(connection: DBConnection): JournalføringService {
            return JournalføringService(
                pdfService = PdfService.konstruer(connection),
                brevbestillingRepository = BrevbestillingRepository.konstruer(connection),
                personinfoGateway = PdlGateway(),
                journalføringGateway = DokarkivGateway(),
                journalpostRepository = JournalpostRepository.konstruer(connection),
                mottakerRepository = MottakerRepository.konstruer(connection),
            )
        }
    }

    fun journalførBrevbestilling(referanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hent(referanse)

        val mottakere = mottakerRepository.hentMottakere(bestilling.id)
        require(mottakere.isNotEmpty()) {
            "Det må være minst én mottaker for å kunne journalføre brevbestilling."
        }

        check(bestilling.brukerIdent != null) {
            "Kan ikke journalføre brev for bestilling der brukerIdent er null"
        }

        val personinfo = personinfoGateway.hentPersoninfo(bestilling.brukerIdent)

        val pdf = pdfService.genererPdfForJournalføring(bestilling, personinfo)

        val tittelBrev = if (bestilling.erBestillingMedBrevmal()) {
            checkNotNull(bestilling.brevmal?.tilBrevmal()?.overskrift)
        } else {
            checkNotNull(bestilling.brev?.overskrift)
        }

        val tittelJournalpost = if (bestilling.erBestillingMedBrevmal()) {
            bestilling.brevmal?.tilBrevmal()?.journalposttittel
        } else {
            bestilling.brev?.journalpostTittel
        } ?: tittelBrev

        mottakere.forEach { mottaker ->
            journalførBrevbestilling(
                bestilling = bestilling,
                mottaker = mottaker,
                personinfo = personinfo,
                pdf = pdf,
                tittelJournalpost = if (mottaker.type == Mottaker.Type.KOPI) "$tittelJournalpost (kopi)" else tittelJournalpost,
                tittelBrev = tittelBrev
            )
        }
    }

    private fun journalførBrevbestilling(
        bestilling: Brevbestilling,
        mottaker: Mottaker,
        personinfo: Personinfo,
        pdf: Pdf,
        tittelJournalpost: String,
        tittelBrev: String,
    ) {
        requireNotNull(mottaker.id) {
            "Mottaker må være lagret i databasen før journalføring"
        }
        val journalpost = journalpostRepository.hentHvisEksisterer(mottaker.id)
        if (journalpost != null) {
            // Journalpost finnes allerede, ingenting å gjøre
            return
        }
        val journalføringData = JournalføringData(
            brukerFnr = personinfo.personIdent,
            mottakerIdent = mottaker.ident,
            mottakerType = mottaker.identType?.let { MottakerType.valueOf(it.name) },
            mottakerNavn = mottaker.navnOgAdresse?.navn,
            fagsak = journalføringsfagsak(bestilling),
            eksternReferanseId = mottaker.bestillingMottakerReferanse,
            tittelJournalpost = tittelJournalpost,
            tittelBrev = tittelBrev,
            brevkode = bestilling.brevtype.name,
            overstyrInnsynsregel = false,
        )

        val forsøkFerdigstill = ferdigstillVedOpprettelseAvJournalpost(bestilling)
        val response = journalføringGateway.journalførBrev(
            journalføringData = journalføringData,
            pdf = pdf,
            forsøkFerdigstill = forsøkFerdigstill,
        )

        journalpostRepository.lagreJournalpost(
            response.journalpostId,
            response.journalpostferdigstilt,
            mottakerId = mottaker.id
        )
    }

    fun tilknyttVedlegg(referanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hent(referanse)
        val vedlegg = bestilling.vedlegg
        if (vedlegg.isEmpty()) return

        val journalposter = journalpostRepository.hentAlleFor(referanse)
        journalposter.forEach {
            journalføringGateway.tilknyttVedlegg(it.journalpostId, vedlegg)
        }
    }

    fun ferdigstillJournalpost(referanse: BrevbestillingReferanse) {
        val journalposter = journalpostRepository.hentAlleFor(referanse)
        journalposter.forEach { journalpost ->
            if (!journalpost.ferdigstilt) {
                journalføringGateway.ferdigstillJournalpost(journalpost.journalpostId)
                journalpostRepository.lagreJournalpostFerdigstilt(journalpost.journalpostId, true)
            }
        }
    }

    private fun ferdigstillVedOpprettelseAvJournalpost(bestilling: Brevbestilling): Boolean {
        return bestilling.vedlegg.isEmpty()
    }

    private fun journalføringsfagsak(bestilling: Brevbestilling): Fagsak {
        if (bestilling.brevtype.journalføresPåArenasak()) {
            val arenaSaksId = checkNotNull(bestilling.arenaSaksId) {
                "Brevtype ${bestilling.brevtype} krever arenaSaksId for journalføring."
            }
            return Fagsak(arenaSaksId.id, Fagsaksystem.ARENA)
        }
        return Fagsak(bestilling.saksnummer.nummer, Fagsaksystem.KELVIN)
    }
}
