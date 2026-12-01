package no.nav.aap.brev

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import kotlinx.coroutines.runBlocking
import no.nav.aap.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.brev.bestilling.BrevbestillingService
import no.nav.aap.brev.bestilling.JournalpostRepository
import no.nav.aap.brev.bestilling.Mottaker
import no.nav.aap.brev.kontrakt.BestillBrevResponse
import no.nav.aap.brev.kontrakt.BestillBrevV2Request
import no.nav.aap.brev.kontrakt.BrevbestillingResponse
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.no.nav.aap.brev.test.Fakes
import no.nav.aap.brev.test.randomBrukerIdent
import no.nav.aap.brev.test.randomJournalpostId
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.httpklient.httpclient.ClientConfig
import no.nav.aap.komponenter.httpklient.httpclient.RestClient
import no.nav.aap.komponenter.httpklient.httpclient.error.DefaultResponseHandler
import no.nav.aap.komponenter.httpklient.httpclient.post
import no.nav.aap.komponenter.httpklient.httpclient.request.GetRequest
import no.nav.aap.komponenter.httpklient.httpclient.request.PostRequest
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.azurecc.AzureM2MTokenProvider
import no.nav.aap.komponenter.json.DefaultJsonMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.testcontainers.containers.wait.strategy.HostPortWaitStrategy
import org.testcontainers.postgresql.PostgreSQLContainer
import java.net.URI
import java.time.Duration
import java.time.temporal.ChronoUnit
import java.util.*

class BestillingApiTest {

    companion object {
        private val postgres = postgreSQLContainer()

        init {
            Fakes.start()
        }

        private val dbConfig = DbConfig(
            jdbcUrl = "${postgres.jdbcUrl}&user=${postgres.username}&password=${postgres.password}",
        )
        private val restClient = RestClient(
            config = ClientConfig(scope = "brev"),
            tokenProvider = AzureM2MTokenProvider,
            responseHandler = DefaultResponseHandler()
        )

        // Starter server
        private val server = embeddedServer(Netty, port = 0) { server(dbConfig) }.start()

        @JvmStatic
        @AfterAll
        fun afterAll() {
            server.stop()
            postgres.close()
        }
    }

    @Test
    fun `bestiller brev`() {
        assertDoesNotThrow {
            restClient.post<_, Unit>(
                uri = URI.create("http://localhost:${server.port()}/").resolve("/api/v2/bestill"),
                request = PostRequest(
                    body = BestillBrevV2Request(
                        saksnummer = "SAK123",
                        brukerIdent = randomBrukerIdent(),
                        behandlingReferanse = UUID.randomUUID(),
                        brevtype = Brevtype.INNVILGELSE,
                        unikReferanse = UUID.randomUUID().toString(),
                        sprak = Språk.NB,
                        faktagrunnlag = emptySet(),
                        ferdigstillAutomatisk = false,
                        vedlegg = emptySet()
                    )
                )
            )
        }
    }

    @Test
    fun `henter bestilling med journalpostId kun for hovedmottaker`() {
        val bestilling = checkNotNull(
            restClient.post<_, BestillBrevResponse>(
                uri = URI.create("http://localhost:${server.port()}/api/v2/bestill"),
                request = PostRequest(
                    body = BestillBrevV2Request(
                        saksnummer = "SAK123",
                        brukerIdent = randomBrukerIdent(),
                        behandlingReferanse = UUID.randomUUID(),
                        brevtype = Brevtype.INNVILGELSE,
                        unikReferanse = UUID.randomUUID().toString(),
                        sprak = Språk.NB,
                        faktagrunnlag = emptySet(),
                        ferdigstillAutomatisk = false,
                    )
                )
            )
        )
        val referanse = BrevbestillingReferanse(bestilling.referanse)
        val uri = URI.create("http://localhost:${server.port()}/api/bestilling/${bestilling.referanse}")

        fun hentBestilling(): BrevbestillingResponse = checkNotNull(
            restClient.get(uri, GetRequest()) { body, _ ->
                DefaultJsonMapper.fromJson<BrevbestillingResponse>(body)
            }
        )

        assertThat(hentBestilling().journalpostId).isNull()

        initDatasource(dbConfig, prometheus).use { dataSource ->
            val mottakere = dataSource.transaction { connection ->
                val service = BrevbestillingService.konstruer(connection)
                val hovedmottaker = service.hentMottakere(referanse).single().copy(ident = randomBrukerIdent())
                val kopimottaker = hovedmottaker.copy(
                    id = null,
                    ident = randomBrukerIdent(),
                    bestillingMottakerReferanse = "${bestilling.referanse}-2",
                    type = Mottaker.Type.KOPI,
                )
                service.oppdaterMottakere(referanse, listOf(hovedmottaker, kopimottaker))
                service.hentMottakere(referanse)
            }
            val hovedmottaker = mottakere.single { it.type == Mottaker.Type.HOVED }
            val kopimottaker = mottakere.single { it.type == Mottaker.Type.KOPI }
            val kopiJournalpostId = randomJournalpostId()
            val hovedJournalpostId = randomJournalpostId()

            dataSource.transaction { connection ->
                JournalpostRepository.konstruer(connection).lagreJournalpost(
                    journalpostId = kopiJournalpostId,
                    journalpostFerdigstilt = true,
                    mottakerId = checkNotNull(kopimottaker.id),
                )
            }

            assertThat(hentBestilling().journalpostId).isNull()

            dataSource.transaction { connection ->
                JournalpostRepository.konstruer(connection).lagreJournalpost(
                    journalpostId = hovedJournalpostId,
                    journalpostFerdigstilt = true,
                    mottakerId = checkNotNull(hovedmottaker.id),
                )
            }

            val response = hentBestilling()
            assertThat(response.journalpostId).isEqualTo(hovedJournalpostId.id)
            assertThat(response.referanse).isEqualTo(bestilling.referanse)
            assertThat(response.mottaker?.ident).isEqualTo(hovedmottaker.ident)
            assertThat(response.kopimottaker?.ident).isEqualTo(kopimottaker.ident)
        }
    }
}

internal fun postgreSQLContainer(): PostgreSQLContainer {
    val postgres = PostgreSQLContainer("postgres:16")
    postgres.waitingFor(HostPortWaitStrategy().withStartupTimeout(Duration.of(60L, ChronoUnit.SECONDS)))
    postgres.start()
    return postgres
}

private fun EmbeddedServer<*, *>.port(): Int =
    runBlocking { this@port.engine.resolvedConnectors() }
        .first { it.type == ConnectorType.HTTP }
        .port
