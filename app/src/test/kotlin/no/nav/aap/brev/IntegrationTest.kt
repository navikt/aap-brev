package no.nav.aap.brev

import no.nav.aap.brev.bestilling.ArenaSaksId
import no.nav.aap.brev.bestilling.BehandlingReferanse
import no.nav.aap.brev.bestilling.Brevbestilling
import no.nav.aap.brev.bestilling.BrevbestillingId
import no.nav.aap.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.brev.bestilling.BrevbestillingRepositoryImpl
import no.nav.aap.brev.bestilling.BrevbestillingService
import no.nav.aap.brev.bestilling.OpprettBrevbestillingResultat
import no.nav.aap.brev.bestilling.Saksnummer
import no.nav.aap.brev.bestilling.UnikReferanse
import no.nav.aap.brev.bestilling.Vedlegg
import no.nav.aap.brev.kontrakt.Brev
import no.nav.aap.brev.kontrakt.BrevdataDto
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.kontrakt.Status
import no.nav.aap.brev.no.nav.aap.brev.test.Fakes
import no.nav.aap.brev.test.fakes.FakeUnleashGateway
import no.nav.aap.brev.unleash.BrevFeature
import no.nav.aap.brev.test.randomBehandlingReferanse
import no.nav.aap.brev.test.randomBrevtype
import no.nav.aap.brev.test.randomBrukerIdent
import no.nav.aap.brev.test.randomSaksnummer
import no.nav.aap.brev.test.randomSpråk
import no.nav.aap.brev.test.randomUnikReferanse
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import kotlin.random.Random

abstract class IntegrationTest {

    companion object {
        @BeforeAll
        @JvmStatic
        fun beforeAll() {
            Fakes.start()
        }
    }

    lateinit var dataSource: TestDataSource
    lateinit var unleashGateway: FakeUnleashGateway

    @BeforeEach
    fun setup() {
        dataSource = TestDataSource()
        unleashGateway = FakeUnleashGateway(*BrevFeature.entries.toTypedArray())
    }

    @AfterEach
    fun tearDown() = dataSource.close()

    fun opprettBrevbestilling(
        brukV3: Boolean = false,
        saksnummer: Saksnummer = randomSaksnummer(),
        brukerIdent: String = randomBrukerIdent(),
        behandlingReferanse: BehandlingReferanse = randomBehandlingReferanse(),
        unikReferanse: UnikReferanse = randomUnikReferanse(),
        brevtype: Brevtype = randomBrevtype(),
        språk: Språk = randomSpråk(),
        faktagrunnlag: Set<Faktagrunnlag> = emptySet(),
        vedlegg: Set<Vedlegg> = emptySet(),
        ferdigstillAutomatisk: Boolean = Random.nextBoolean(),
        arenaSaksId: ArenaSaksId? = null,
    ): OpprettBrevbestillingResultat {
        return dataSource.transaction { connection ->
            val brevbestillingService = BrevbestillingService.konstruer(connection, unleashGateway)
            if (brukV3) {
                brevbestillingService.opprettBestillingV3(
                    saksnummer = saksnummer,
                    brukerIdent = brukerIdent,
                    behandlingReferanse = behandlingReferanse,
                    unikReferanse = unikReferanse,
                    brevtype = brevtype,
                    språk = språk,
                    faktagrunnlag = faktagrunnlag,
                    vedlegg = vedlegg,
                    ferdigstillAutomatisk = ferdigstillAutomatisk,
                    arenaSaksId = arenaSaksId,
                )
            } else {
                brevbestillingService.opprettBestillingV2(
                    saksnummer = saksnummer,
                    brukerIdent = brukerIdent,
                    behandlingReferanse = behandlingReferanse,
                    unikReferanse = unikReferanse,
                    brevtype = brevtype,
                    språk = språk,
                    faktagrunnlag = faktagrunnlag,
                    vedlegg = vedlegg,
                    ferdigstillAutomatisk = ferdigstillAutomatisk,
                    arenaSaksId = arenaSaksId,
                )

            }
        }
    }

    fun hentBestilling(referanse: BrevbestillingReferanse): Brevbestilling {
        return dataSource.transaction { connection ->
            BrevbestillingRepositoryImpl(connection).hent(referanse)
        }
    }

    fun oppdaterBrev(referanse: BrevbestillingReferanse, brev: Brev) {
        dataSource.transaction { connection ->
            val brevbestillingService = BrevbestillingService.konstruer(connection)
            brevbestillingService.oppdaterBrev(referanse, brev)
        }
    }

    fun oppdaterBrevdata(referanse: BrevbestillingReferanse, dto: BrevdataDto) {
        dataSource.transaction { connection ->
            val brevbestillingService = BrevbestillingService.konstruer(connection)
            brevbestillingService.oppdaterBrevdata(referanse, dto)
        }
    }

    fun oppdaterStatus(id: BrevbestillingId, status: Status) {
        dataSource.transaction { connection ->
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)
            brevbestillingRepository.oppdaterStatus(id, status)
        }
    }

    protected fun assertAntallJobber(referanse: BrevbestillingReferanse, forventetAntall: Int) {
        return dataSource.transaction { connection ->
            val brevbestillingService = BrevbestillingService.konstruer(connection)
            val bestilling = brevbestillingService.hent(referanse)

            val query = """
                SELECT count(*) as antall
                FROM JOBB
                WHERE sak_id = ?
            """.trimIndent()

            val antall = connection.queryFirst(query) {
                setParams {
                    setLong(1, bestilling.id.id)
                }
                setRowMapper { row -> row.getInt("antall") }
            }

            assertThat(antall).isEqualTo(forventetAntall)
        }
    }

}