package no.nav.aap.brev.bestilling

import no.nav.aap.brev.IntegrationTest
import no.nav.aap.brev.arkivoppslag.Journalpost
import no.nav.aap.brev.feil.ValideringsfeilException
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.test.fakes.FakeUnleashGateway
import no.nav.aap.brev.test.fakes.gittJournalpostIArkivet
import no.nav.aap.brev.test.randomBehandlingReferanse
import no.nav.aap.brev.test.randomBrukerIdent
import no.nav.aap.brev.test.randomDokumentInfoId
import no.nav.aap.brev.test.randomJournalpostId
import no.nav.aap.brev.test.randomSaksnummer
import no.nav.aap.brev.test.randomUnikReferanse
import no.nav.aap.komponenter.dbconnect.transaction
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class BestillingValideringTest : IntegrationTest() {

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `bestilling går igjennom dersom ingen valideringsfeil`(brukV3: Boolean) {
        val saksnummer = randomSaksnummer()
        val brukerIdent = randomBrukerIdent()
        val dokumentInfoId = randomDokumentInfoId()
        val journalpost = gittJournalpostIArkivet(
            journalpostId = randomJournalpostId(),
            saksnummer = saksnummer,
            dokumentInfoId = dokumentInfoId
        )
        val referanse =
            opprettBrevbestilling(
                brukV3 = brukV3,
                saksnummer = saksnummer,
                brukerIdent = brukerIdent,
                behandlingReferanse = randomBehandlingReferanse(),
                unikReferanse = randomUnikReferanse(),
                brevtype = Brevtype.INNVILGELSE,
                språk = Språk.NB,
                faktagrunnlag = emptySet(),
                vedlegg = setOf(Vedlegg(journalpost.journalpostId, dokumentInfoId)),
                ferdigstillAutomatisk = false,
            ).brevbestilling.referanse

        dataSource.transaction { connection ->
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)

            assertNotNull(brevbestillingRepository.hent(referanse))
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom sak på vedlegg ikke har fagsakId lik bestillingens saksnummer`(brukV3: Boolean) {
        val dokumentInfoId = randomDokumentInfoId()
        val journalpost = gittJournalpostIArkivet(
            journalpostId = randomJournalpostId(),
            saksnummer = randomSaksnummer(),
            dokumentInfoId = dokumentInfoId
        )

        validerFeilVedBestilling(
            brukV3 = brukV3,
            saksnummer = randomSaksnummer(),
            vedlegg = journalpost.somVedlegg(),
            feilmelding = "Ulik sak."
        )
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom sak på vedlegg ikke har fagsystem KELVIN`(brukV3: Boolean) {
        val saksnummer = randomSaksnummer()
        val dokumentInfoId = randomDokumentInfoId()
        val journalpost = gittJournalpostIArkivet(
            journalpostId = randomJournalpostId(),
            saksnummer = saksnummer,
            dokumentInfoId = dokumentInfoId,
            fagsaksystem = "ARENA"
        )

        validerFeilVedBestilling(
            brukV3 = brukV3,
            saksnummer = saksnummer,
            vedlegg = journalpost.somVedlegg(),
            feilmelding = "Ulik sak."
        )
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom sak på vedlegg ikke er sakstype FAGSAK`(brukV3: Boolean) {
        val saksnummer = randomSaksnummer()
        val dokumentInfoId = randomDokumentInfoId()
        val journalpost = gittJournalpostIArkivet(
            journalpostId = randomJournalpostId(),
            saksnummer = saksnummer,
            dokumentInfoId = dokumentInfoId,
            sakstype = "GENERELL_SAK"
        )

        validerFeilVedBestilling(
            brukV3 = brukV3,
            saksnummer = saksnummer,
            vedlegg = journalpost.somVedlegg(),
            feilmelding = "Ulik sak."
        )
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom sak på vedlegg ikke har tema AAP`(brukV3: Boolean) {
        val saksnummer = randomSaksnummer()
        val dokumentInfoId = randomDokumentInfoId()
        val journalpost = gittJournalpostIArkivet(
            journalpostId = randomJournalpostId(),
            saksnummer = saksnummer,
            dokumentInfoId = dokumentInfoId,
            tema = "OPP"
        )

        validerFeilVedBestilling(
            brukV3 = brukV3,
            saksnummer = saksnummer,
            vedlegg = journalpost.somVedlegg(),
            feilmelding = "Ulik sak."
        )
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom vedlegg ikke journalstatus FERDIGSTILT, EKSPEDERT eller FEILREGISTRERT`(brukV3: Boolean) {
        val saksnummer = randomSaksnummer()
        val dokumentInfoId = randomDokumentInfoId()
        val journalpost = gittJournalpostIArkivet(
            journalpostId = randomJournalpostId(),
            saksnummer = saksnummer,
            dokumentInfoId = dokumentInfoId,
            journalstatus = "JOURNALFOERT"
        )

        validerFeilVedBestilling(
            brukV3 = brukV3,
            saksnummer = saksnummer,
            vedlegg = journalpost.somVedlegg(),
            feilmelding = "Feil status JOURNALFOERT."
        )
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom vedlegg ikke har dokumentet i arkivet`(brukV3: Boolean) {
        val saksnummer = randomSaksnummer()
        val journalpost = gittJournalpostIArkivet(
            journalpostId = randomJournalpostId(),
            saksnummer = saksnummer,
            dokumentInfoId = randomDokumentInfoId(),
        )

        validerFeilVedBestilling(
            brukV3 = brukV3,
            saksnummer = saksnummer,
            vedlegg = setOf(Vedlegg(journalpost.journalpostId, randomDokumentInfoId())),
            feilmelding = "Fant ikke dokument i journalpost."
        )
    }

    private fun Journalpost.somVedlegg(): Set<Vedlegg> {
        return dokumenter.map { Vedlegg(journalpostId, it.dokumentInfoId) }.toSet()
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `bestilling med arenaSaksId går igjennom for brevtype som journalføres på Arena-sak`(brukV3: Boolean) {
        val bestilling = opprettBrevbestilling(
            brukV3 = brukV3,
            brevtype = Brevtype.VEDTAK_11_12_ARENA,
            ferdigstillAutomatisk = false,
            arenaSaksId = ArenaSaksId("arena-123"),
        ).brevbestilling

        assertThat(hentBestilling(bestilling.referanse).arenaSaksId).isEqualTo(ArenaSaksId("arena-123"))
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom feature toggle for Arena-brev er av`(brukV3: Boolean) {
        unleashGateway = FakeUnleashGateway()

        val exception = assertThrows<ValideringsfeilException> {
            opprettBrevbestilling(
                brukV3 = brukV3,
                brevtype = Brevtype.VEDTAK_11_12_ARENA,
                ferdigstillAutomatisk = false,
                arenaSaksId = ArenaSaksId("arena-123"),
            )
        }
        assertThat(exception.message).endsWith("er ikke aktivert.")
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom brevtype som journalføres på Arena-sak mangler arenaSaksId`(brukV3: Boolean) {
        val exception = assertThrows<ValideringsfeilException> {
            opprettBrevbestilling(
                brukV3 = brukV3,
                brevtype = Brevtype.VEDTAK_11_12_ARENA,
                ferdigstillAutomatisk = false,
                arenaSaksId = null,
            )
        }
        assertThat(exception.message).endsWith("krever arenaSaksId.")
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom arenaSaksId er blank`(brukV3: Boolean) {
        val exception = assertThrows<ValideringsfeilException> {
            opprettBrevbestilling(
                brukV3 = brukV3,
                brevtype = Brevtype.VEDTAK_11_12_ARENA,
                ferdigstillAutomatisk = false,
                arenaSaksId = ArenaSaksId(" "),
            )
        }
        assertThat(exception.message).endsWith("krever arenaSaksId.")
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom annen brevtype sender arenaSaksId`(brukV3: Boolean) {
        val exception = assertThrows<ValideringsfeilException> {
            opprettBrevbestilling(
                brukV3 = brukV3,
                brevtype = Brevtype.INNVILGELSE,
                ferdigstillAutomatisk = false,
                arenaSaksId = ArenaSaksId("arena-123"),
            )
        }
        assertThat(exception.message).endsWith("støtter ikke arenaSaksId.")
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `validering feiler dersom brevtype som journalføres på Arena-sak har vedlegg`(brukV3: Boolean) {
        val exception = assertThrows<ValideringsfeilException> {
            opprettBrevbestilling(
                brukV3 = brukV3,
                brevtype = Brevtype.VEDTAK_11_12_ARENA,
                ferdigstillAutomatisk = false,
                arenaSaksId = ArenaSaksId("arena-123"),
                vedlegg = setOf(Vedlegg(randomJournalpostId(), randomDokumentInfoId())),
            )
        }
        assertThat(exception.message).endsWith("støtter ikke vedlegg.")
    }

    private fun validerFeilVedBestilling(
        brukV3: Boolean,
        saksnummer: Saksnummer,
        vedlegg: Set<Vedlegg>,
        feilmelding: String,
    ) {
        dataSource.transaction { connection ->
            val exception = assertThrows<ValideringsfeilException> {
                opprettBrevbestilling(
                    brukV3 = brukV3,
                    saksnummer = saksnummer,
                    brukerIdent = randomBrukerIdent(),
                    behandlingReferanse = randomBehandlingReferanse(),
                    unikReferanse = randomUnikReferanse(),
                    brevtype = Brevtype.INNVILGELSE,
                    språk = Språk.NB,
                    faktagrunnlag = emptySet(),
                    vedlegg = vedlegg,
                    ferdigstillAutomatisk = false,
                )
            }
            assertThat(exception.message).endsWith(feilmelding)
        }
    }
}
