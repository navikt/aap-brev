package no.nav.aap.brev.bestilling

import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.Rolle
import no.nav.aap.brev.kontrakt.SignaturGrunnlag
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.kontrakt.Status
import no.nav.aap.brev.prosessering.ProsesseringStatus
import no.nav.aap.brev.test.FileUtils
import no.nav.aap.brev.test.fakes.brev
import no.nav.aap.brev.test.randomBehandlingReferanse
import no.nav.aap.brev.test.randomBrukerIdent
import no.nav.aap.brev.test.randomDokumentInfoId
import no.nav.aap.brev.test.randomJournalpostId
import no.nav.aap.brev.test.randomNavIdent
import no.nav.aap.brev.test.randomSaksnummer
import no.nav.aap.brev.test.randomUnikReferanse
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.json.DefaultJsonMapper
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class BrevbestillingRepositoryImplTest {

    private lateinit var dataSource: TestDataSource

    @BeforeEach
    fun setup() {
        dataSource = TestDataSource()
    }

    @AfterEach
    fun tearDown() = dataSource.close()

    @Test
    fun `lagrer og henter arenaSaksId`() {
        dataSource.transaction { connection ->
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)
            val arenaSaksId = ArenaSaksId("arena-123")

            val bestilling = brevbestillingRepository.opprettBestilling(
                saksnummer = randomSaksnummer(),
                brukerIdent = randomBrukerIdent(),
                behandlingReferanse = randomBehandlingReferanse(),
                unikReferanse = randomUnikReferanse(),
                brevtype = Brevtype.VEDTAK_11_12_ARENA,
                språk = Språk.NB,
                vedlegg = emptySet(),
                arenaSaksId = arenaSaksId,
            )

            assertEquals(arenaSaksId, bestilling.arenaSaksId)
            assertEquals(arenaSaksId, brevbestillingRepository.hent(bestilling.referanse).arenaSaksId)
        }
    }

    @Test
    fun `lagrer, henter og oppdaterer`() {
        dataSource.transaction { connection ->
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)

            val saksnummer = randomSaksnummer()
            val brukerIdent = randomBrukerIdent()
            val behandlingReferanse = randomBehandlingReferanse()
            val unikReferanse = randomUnikReferanse()
            val brevtype = Brevtype.INNVILGELSE
            val språk = Språk.NB
            val vedlegg = setOf(
                Vedlegg(journalpostId = randomJournalpostId(), randomDokumentInfoId()),
                Vedlegg(journalpostId = randomJournalpostId(), randomDokumentInfoId()),
            )
            val brev = brev()
            val brevmal = FileUtils.lesFilTilJson<BrevmalJson>("brevmal.json")
            val brevdata = Brevdata(
                delmaler = listOf(Brevdata.Delmal("1"), Brevdata.Delmal("2")),
                faktagrunnlag = listOf(
                    Brevdata.Faktagrunnlag("A", "v1"),
                    Brevdata.Faktagrunnlag("B", "v2")
                ),
                tabeller = listOf(
                    Brevdata.Tabell(
                        tekniskNavn = "TABELL_1",
                        rader = listOf(
                            Brevdata.Tabell.Rad(
                                celler = listOf(
                                    Brevdata.Tabell.Rad.Celle("KOLONNE_A", "Verdi A1"),
                                    Brevdata.Tabell.Rad.Celle("KOLONNE_B", "Verdi B1"),
                                )
                            )
                        )
                    ),
                    Brevdata.Tabell(
                        tekniskNavn = "TABELL_2",
                        rader = listOf(
                            Brevdata.Tabell.Rad(
                                celler = listOf(
                                    Brevdata.Tabell.Rad.Celle("KOLONNE_X", "Verdi X1"),
                                    Brevdata.Tabell.Rad.Celle("KOLONNE_Y", "Verdi Y1"),
                                )
                            )
                        )
                    ),
                ),
                valg = listOf(
                    Brevdata.Valg("4", "5"),
                ),
                betingetTekst = listOf(Brevdata.BetingetTekst("8"), Brevdata.BetingetTekst("9")),
                fritekster = listOf(Brevdata.Fritekst("10", "11", DefaultJsonMapper.fromJson("""{"fritekst": "def"}""")))
            )
            val signaturNavIdent1 = randomNavIdent()
            val signaturNavIdent2 = randomNavIdent()
            val signaturer = listOf(
                SignaturGrunnlag(signaturNavIdent1, null, null),
                SignaturGrunnlag(signaturNavIdent2, Rolle.KVALITETSSIKRER, "1234"),
            )
            val journalpostId = randomJournalpostId()

            var bestilling =
                brevbestillingRepository.opprettBestilling(
                    saksnummer = saksnummer,
                    brukerIdent = brukerIdent,
                    behandlingReferanse = behandlingReferanse,
                    unikReferanse = unikReferanse,
                    brevtype = brevtype,
                    språk = språk,
                    vedlegg = vedlegg
                )

            assertEquals(saksnummer, bestilling.saksnummer)
            assertEquals(brukerIdent, bestilling.brukerIdent)
            assertEquals(behandlingReferanse, bestilling.behandlingReferanse)
            assertEquals(unikReferanse, bestilling.unikReferanse)
            assertEquals(brevtype, bestilling.brevtype)
            assertEquals(språk, bestilling.språk)
            assertEquals(vedlegg, bestilling.vedlegg)
            assertNull(bestilling.arenaSaksId)
            assertNull(bestilling.brev)
            assertNull(bestilling.status)
            assertNull(bestilling.prosesseringStatus)

            brevbestillingRepository.oppdaterBrev(bestilling.referanse, brev)
            bestilling = brevbestillingRepository.hent(bestilling.referanse)

            assertEquals(brev, bestilling.brev)

            brevbestillingRepository.oppdaterBrevmal(bestilling.id, brevmal)
            bestilling = brevbestillingRepository.hent(bestilling.referanse)

            assertEquals(brevmal, bestilling.brevmal)

            brevbestillingRepository.oppdaterBrevdata(bestilling.id, brevdata)
            bestilling = brevbestillingRepository.hent(bestilling.referanse)

            assertEquals(brevdata, bestilling.brevdata)

            brevbestillingRepository.oppdaterStatus(
                bestilling.id,
                Status.UNDER_ARBEID
            )
            bestilling = brevbestillingRepository.hent(bestilling.referanse)

            assertEquals(Status.UNDER_ARBEID, bestilling.status)

            brevbestillingRepository.oppdaterProsesseringStatus(
                bestilling.referanse,
                ProsesseringStatus.STARTET
            )
            bestilling = brevbestillingRepository.hent(bestilling.referanse)

            assertEquals(ProsesseringStatus.STARTET, bestilling.prosesseringStatus)

            brevbestillingRepository.lagreSignaturer(bestilling.id, signaturer)
            bestilling = brevbestillingRepository.hent(bestilling.referanse)

            assertEquals(
                listOf(
                    SorterbarSignatur(signaturNavIdent1, 1, null, null),
                    SorterbarSignatur(signaturNavIdent2, 2, Rolle.KVALITETSSIKRER, "1234")
                ),
                bestilling.signaturer
            )

            bestilling = brevbestillingRepository.hent(bestilling.referanse)

            assertEquals(bestilling, brevbestillingRepository.hent(unikReferanse))
            assertEquals(
                brevbestillingRepository.hent(bestilling.referanse),
                brevbestillingRepository.hentForOppdatering(bestilling.referanse)
            )
        }
    }
}
