package no.nav.aap.brev.bestilling

import no.nav.aap.brev.arkivoppslag.ArkivoppslagGateway
import no.nav.aap.brev.arkivoppslag.SafGateway
import no.nav.aap.brev.feil.ValideringsfeilException
import no.nav.aap.brev.feil.valider
import no.nav.aap.brev.innhold.BrevbyggerService
import no.nav.aap.brev.innhold.BrevinnholdService
import no.nav.aap.brev.innhold.FaktagrunnlagService
import no.nav.aap.brev.innhold.alleFaktagrunnlag
import no.nav.aap.brev.innhold.ikkeRedigerbartInnhold
import no.nav.aap.brev.innhold.kanFerdigstillesAutomatisk
import no.nav.aap.brev.kontrakt.Brev
import no.nav.aap.brev.kontrakt.BrevdataDto
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import no.nav.aap.brev.kontrakt.SignaturGrunnlag
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.kontrakt.Status
import no.nav.aap.brev.prosessering.ProsesserBrevbestillingJobbUtfører
import no.nav.aap.brev.prosessering.ProsesseringStatus
import no.nav.aap.brev.prosessering.medBestillingsreferanse
import no.nav.aap.brev.unleash.BrevFeature
import no.nav.aap.brev.unleash.UnleashGateway
import no.nav.aap.brev.unleash.UnleashGatewayImpl
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.json.DefaultJsonMapper
import no.nav.aap.motor.FlytJobbRepository
import no.nav.aap.motor.JobbInput
import org.slf4j.LoggerFactory

class BrevbestillingService(
    private val brevbestillingRepository: BrevbestillingRepository,
    private val mottakerRepository: MottakerRepository,
    private val jobbRepository: FlytJobbRepository,
    private val arkivoppslagGateway: ArkivoppslagGateway,
    private val brevinnholdService: BrevinnholdService,
    private val faktagrunnlagService: FaktagrunnlagService,
    private val brevbyggerService: BrevbyggerService,
    private val unleashGateway: UnleashGateway,
) {

    companion object {
        fun konstruer(
            connection: DBConnection,
            unleashGateway: UnleashGateway = UnleashGatewayImpl,
        ): BrevbestillingService {
            return BrevbestillingService(
                brevbestillingRepository = BrevbestillingRepository.konstruer(connection),
                mottakerRepository = MottakerRepository.konstruer(connection),
                jobbRepository = FlytJobbRepository(connection),
                arkivoppslagGateway = SafGateway(),
                brevinnholdService = BrevinnholdService.konstruer(connection),
                faktagrunnlagService = FaktagrunnlagService.konstruer(connection),
                brevbyggerService = BrevbyggerService.konstruer(connection),
                unleashGateway = unleashGateway,
            )
        }
    }

    private val log = LoggerFactory.getLogger(BrevbestillingService::class.java)

    fun opprettBestillingV2(
        saksnummer: Saksnummer,
        brukerIdent: String,
        behandlingReferanse: BehandlingReferanse,
        unikReferanse: UnikReferanse,
        brevtype: Brevtype,
        språk: Språk,
        faktagrunnlag: Set<Faktagrunnlag>,
        vedlegg: Set<Vedlegg>,
        ferdigstillAutomatisk: Boolean,
        arenaSaksId: ArenaSaksId? = null,
    ): OpprettBrevbestillingResultat {
        valider(!brevtype.journalføresPåArenasak()) {
            "Brevtype $brevtype støttes ikke i v2. Bruk /api/v3/bestill."
        }
        validerForespørsel(brevtype, vedlegg, ferdigstillAutomatisk, arenaSaksId)

        val resultat = opprettBestilling(
            saksnummer = saksnummer,
            brukerIdent = brukerIdent,
            behandlingReferanse = behandlingReferanse,
            unikReferanse = unikReferanse,
            brevtype = brevtype,
            språk = språk,
            vedlegg = vedlegg,
            arenaSaksId = arenaSaksId,
        )

        if (resultat.alleredeOpprettet) {
            return resultat
        }

        val bestillingId = resultat.brevbestilling.id
        val bestillingReferanse = resultat.brevbestilling.referanse

        brevinnholdService.hentOgLagreBrev(bestillingReferanse)

        faktagrunnlagService.fyllInnFaktagrunnlag(bestillingReferanse, faktagrunnlag)

        mottakerRepository.lagreMottakere(
            bestillingId, listOf(brukerTilMottaker(resultat.brevbestilling))
        )

        if (ferdigstillAutomatisk) {
            val oppdatertBrev = checkNotNull(brevbestillingRepository.hent(bestillingReferanse).brev)
            if (oppdatertBrev.kanFerdigstillesAutomatisk()) {
                log.info("Ferdigstiller brev automatisk (brevtype=$brevtype)")
                brevbestillingRepository.oppdaterStatus(bestillingId, Status.FERDIGSTILT)
                leggTilJobb(resultat.brevbestilling)
            } else {
                throw ValideringsfeilException("Kan ikke ferdigstille brev automatisk")
            }
        } else {
            brevbestillingRepository.oppdaterStatus(bestillingId, Status.UNDER_ARBEID)
        }

        return OpprettBrevbestillingResultat(
            brevbestilling = brevbestillingRepository.hent(bestillingReferanse),
            alleredeOpprettet = false
        )
    }

    fun opprettBestillingV3(
        saksnummer: Saksnummer,
        brukerIdent: String,
        behandlingReferanse: BehandlingReferanse,
        unikReferanse: UnikReferanse,
        brevtype: Brevtype,
        språk: Språk,
        faktagrunnlag: Set<Faktagrunnlag>,
        vedlegg: Set<Vedlegg>,
        ferdigstillAutomatisk: Boolean,
        signaturer: List<SignaturGrunnlag> = emptyList(),
        arenaSaksId: ArenaSaksId? = null,
    ): OpprettBrevbestillingResultat {
        validerForespørsel(brevtype, vedlegg, ferdigstillAutomatisk, arenaSaksId)

        val resultat = opprettBestilling(
            saksnummer = saksnummer,
            brukerIdent = brukerIdent,
            behandlingReferanse = behandlingReferanse,
            unikReferanse = unikReferanse,
            brevtype = brevtype,
            språk = språk,
            vedlegg = vedlegg,
            arenaSaksId = arenaSaksId,
        )

        if (resultat.alleredeOpprettet) {
            return resultat
        }

        val bestillingId = resultat.brevbestilling.id
        val bestillingReferanse = resultat.brevbestilling.referanse

        brevinnholdService.hentOgLagreBrevmal(bestillingReferanse)

        brevbyggerService.lagreInitiellBrevdata(bestillingReferanse, faktagrunnlag)

        if (signaturer.isNotEmpty()) {
            log.info("Lagrer signaturer")
            brevbestillingRepository.lagreSignaturer(bestillingId, signaturer)
        } else {
            log.info("Lagrer ikke signaturer")
        }

        mottakerRepository.lagreMottakere(
            bestillingId, listOf(brukerTilMottaker(resultat.brevbestilling))
        )

        if (ferdigstillAutomatisk) {
            brevbyggerService.validerAutomatiskFerdigstilling(bestillingReferanse)
            validerAutomatiskeBrevSignaturer(brevtype, signaturer)
            log.info("Ferdigstiller brev automatisk")

            brevbestillingRepository.oppdaterStatus(bestillingId, Status.FERDIGSTILT)
            leggTilJobb(resultat.brevbestilling)
        } else {
            brevbestillingRepository.oppdaterStatus(bestillingId, Status.UNDER_ARBEID)
        }

        return OpprettBrevbestillingResultat(
            brevbestilling = brevbestillingRepository.hent(bestillingReferanse),
            alleredeOpprettet = false
        )
    }

    private fun opprettBestilling(
        saksnummer: Saksnummer,
        brukerIdent: String?,
        behandlingReferanse: BehandlingReferanse,
        unikReferanse: UnikReferanse,
        brevtype: Brevtype,
        språk: Språk,
        vedlegg: Set<Vedlegg>,
        arenaSaksId: ArenaSaksId?,
    ): OpprettBrevbestillingResultat {
        val eksisterendeBestilling = brevbestillingRepository.hent(unikReferanse)
        if (eksisterendeBestilling != null) {
            if (erDuplikatBestilling(
                    eksisterendeBestilling = eksisterendeBestilling,
                    saksnummer = saksnummer,
                    brukerIdent = brukerIdent,
                    behandlingReferanse = behandlingReferanse,
                    unikReferanse = unikReferanse,
                    brevtype = brevtype,
                    språk = språk,
                    vedlegg = vedlegg,
                    arenaSaksId = arenaSaksId,
                )
            ) {
                log.info("Fant eksisterende bestilling med referanse=${eksisterendeBestilling.referanse.referanse}")
                return OpprettBrevbestillingResultat(
                    brevbestilling = eksisterendeBestilling,
                    alleredeOpprettet = true
                )
            } else {
                throw IllegalStateException("Bestilling med unikReferanse=${unikReferanse.referanse} finnnes allerede, men er ikke samme bestilling.")
            }
        }

        validerBestilling(saksnummer, brevtype, vedlegg)

        val bestilling = brevbestillingRepository.opprettBestilling(
            saksnummer = saksnummer,
            brukerIdent = brukerIdent,
            behandlingReferanse = behandlingReferanse,
            unikReferanse = unikReferanse,
            brevtype = brevtype,
            språk = språk,
            vedlegg = vedlegg,
            arenaSaksId = arenaSaksId,
        )

        log.info("Bestilling opprettet med referanse=${bestilling.referanse.referanse}")
        return OpprettBrevbestillingResultat(
            brevbestilling = bestilling,
            alleredeOpprettet = false
        )
    }

    fun hent(referanse: BrevbestillingReferanse): Brevbestilling {
        return brevbestillingRepository.hent(referanse)
    }

    fun hentMottakere(referanse: BrevbestillingReferanse): List<Mottaker> {
        val bestilling = brevbestillingRepository.hent(referanse)
        return mottakerRepository.hentMottakere(bestilling.id)
    }

    fun oppdaterMottakere(
        referanse: BrevbestillingReferanse,
        mottakere: List<Mottaker>,
    ) {
        val bestilling = brevbestillingRepository.hentForOppdatering(referanse)

        valider(bestilling.status == Status.UNDER_ARBEID) {
            "Forsøkte å oppdatere mottakere i bestilling med status=${bestilling.status}"
        }

        validerMottakere(mottakere)

        mottakerRepository.oppdaterMottakere(
            bestilling.id,
            mottakere,
        )
    }

    fun oppdaterBrev(referanse: BrevbestillingReferanse, oppdatertBrev: Brev) {
        validerOppdatering(referanse, oppdatertBrev)
        brevbestillingRepository.oppdaterBrev(referanse, oppdatertBrev)
    }

    fun oppdaterBrevdata(referanse: BrevbestillingReferanse, dto: BrevdataDto) {
        val bestilling = brevbestillingRepository.hent(referanse)
        validerOppdaterBrevdata(bestilling)
        val eksisterendeBrevdata = bestilling.brevdata
            ?: throw IllegalStateException("Forsøker å oppdatere brevdata på bestilling som mangler brevdata")
        brevbestillingRepository.oppdaterBrevdata(bestilling.id, eksisterendeBrevdata.oppdater(dto))
    }

    fun ferdigstill(
        referanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>?,
        mottakere: List<Mottaker>
    ) {
        val bestilling = brevbestillingRepository.hentForOppdatering(referanse)

        if (bestilling.status == Status.FERDIGSTILT) {
            log.warn("Forsøkte å ferdigstille allerede ferdigstilt bestilling.")
            return
        }

        validerFerdigstilling(bestilling)

        if (mottakere.isEmpty()) {
            val lagredeMottakere = mottakerRepository.hentMottakere(bestilling.id)
            // Midlertidig løsning siden ferdigstilling uten mottakere skjer enkelte steder i løsningen.
            // Burde skille ut i to ulike endepunkter (v1 og v3, tilsvarende bestill).
            runCatching { validerMottakere(lagredeMottakere) }
                .onFailure {
                    log.warn(
                        "Validering av lagrede mottakere feilet - defaulter til bruker som mottaker",
                        it
                    )
                }
        }

        brevbestillingRepository.oppdaterStatus(bestilling.id, Status.FERDIGSTILT)

        if (signaturer != null) {
            brevbestillingRepository.lagreSignaturer(bestilling.id, signaturer)
        }

        mottakerRepository.lagreMottakere(
            bestilling.id,
            mottakere.ifEmpty {
                listOf(brukerTilMottaker(bestilling))
            }
        )

        leggTilJobb(bestilling)
    }

    fun avbryt(referanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hentForOppdatering(referanse)

        valider(bestilling.status == Status.UNDER_ARBEID) {
            "Kan ikke avbryte brevbestilling med status ${bestilling.status}"
        }

        brevbestillingRepository.oppdaterStatus(bestilling.id, Status.AVBRUTT)
        brevbestillingRepository.oppdaterProsesseringStatus(referanse, ProsesseringStatus.AVBRUTT)
    }

    fun gjenoppta(referanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hentForOppdatering(referanse)

        valider(bestilling.status == Status.AVBRUTT) {
            "Kan ikke gjenoppta brevbestilling med status ${bestilling.status}"
        }

        brevbestillingRepository.oppdaterStatus(bestilling.id, Status.UNDER_ARBEID)
        brevbestillingRepository.nullstillProsesseringStatus(referanse)
    }

    private fun brukerTilMottaker(brevbestilling: Brevbestilling): Mottaker {
        return Mottaker(
            ident = brevbestilling.brukerIdent,
            identType = IdentType.FNR,
            bestillingMottakerReferanse = "${brevbestilling.referanse.referanse}-1",
            type = Mottaker.Type.HOVED,
        )
    }

    // Sjekker som bare avhenger av forespørselen. Kjøres før duplikatsjekken,
    // siden en gyldig duplikat alltid består dem.
    private fun validerForespørsel(
        brevtype: Brevtype,
        vedlegg: Set<Vedlegg>,
        ferdigstillAutomatisk: Boolean,
        arenaSaksId: ArenaSaksId?,
    ) {
        if (brevtype.journalføresPåArenasak()) {
            valider(arenaSaksId != null && arenaSaksId.id.isNotBlank()) {
                "Brevtype $brevtype krever arenaSaksId."
            }
            valider(vedlegg.isEmpty()) {
                "Brevtype $brevtype støtter ikke vedlegg."
            }
            valider(ferdigstillAutomatisk) {
                "Brevtype $brevtype må ferdigstilles automatisk."
            }
        } else {
            valider(arenaSaksId == null) {
                "Brevtype $brevtype støtter ikke arenaSaksId."
            }
        }
    }

    // Sjekker som avhenger av tilstand utenfor forespørselen (toggle, arkiv). Kjøres etter
    // duplikatsjekken, slik at nye forsøk på en eksisterende bestilling gir samme svar.
    private fun validerBestilling(
        saksnummer: Saksnummer,
        brevtype: Brevtype,
        vedlegg: Set<Vedlegg>,
    ) {
        if (brevtype.journalføresPåArenasak()) {
            valider(unleashGateway.isEnabled(BrevFeature.Vedtak1112Arena)) {
                "Brevtype $brevtype er ikke aktivert."
            }
        }

        if (vedlegg.isNotEmpty()) {
            vedlegg.forEach { (journalpostId, dokumentInfoId) ->
                val journalpost = arkivoppslagGateway.hentJournalpost(journalpostId)
                val sak = journalpost.sak
                val feilmelding =
                    "Kan ikke legge ved dokument, dokumentInfoId=${dokumentInfoId.id} fra journalpostId=${journalpostId.id} i bestilling for sak ${saksnummer.nummer}"
                valider(
                    sak.fagsakId == saksnummer.nummer &&
                            sak.fagsaksystem == "KELVIN" &&
                            sak.sakstype == "FAGSAK" &&
                            sak.tema == "AAP"
                ) {
                    "$feilmelding: Ulik sak."
                }

                val tillatteJournalstatuser = setOf("FERDIGSTILT", "EKSPEDERT", "FEILREGISTRERT")
                valider(tillatteJournalstatuser.contains(journalpost.journalstatus)) {
                    "$feilmelding: Feil status ${journalpost.journalstatus}."
                }

                val dokument = journalpost.dokumenter.find { it.dokumentInfoId == dokumentInfoId }
                valider(dokument != null) {
                    "$feilmelding: Fant ikke dokument i journalpost."
                }
            }
        }
    }

    private fun validerFerdigstilling(bestilling: Brevbestilling) {
        val feilmelding =
            "Kan ikke ferdigstille brevbestilling med referanse=${bestilling.referanse.referanse}"

        valider(bestilling.status == Status.UNDER_ARBEID) {
            "$feilmelding: Bestillingen er i feil status for ferdigstilling, status=${bestilling.status}"
        }

        if (bestilling.erBestillingMedBrevmal()) {
            brevbyggerService.validerFerdigstilling(bestilling.referanse)
        } else {
            checkNotNull(bestilling.brev)

            val faktagrunnlag = bestilling.brev.alleFaktagrunnlag()
            valider(faktagrunnlag.isEmpty()) {
                val faktagrunnlagString = faktagrunnlag.joinToString(separator = ",", transform = { it.tekniskNavn })
                "$feilmelding: Brevet mangler utfylling av faktagrunnlag med teknisk navn: $faktagrunnlagString."
            }
        }
    }

    private fun erDuplikatBestilling(
        eksisterendeBestilling: Brevbestilling,
        saksnummer: Saksnummer,
        brukerIdent: String?,
        behandlingReferanse: BehandlingReferanse,
        unikReferanse: UnikReferanse,
        brevtype: Brevtype,
        språk: Språk,
        vedlegg: Set<Vedlegg>,
        arenaSaksId: ArenaSaksId?,
    ): Boolean {
        return eksisterendeBestilling.saksnummer == saksnummer &&
                eksisterendeBestilling.arenaSaksId == arenaSaksId &&
                eksisterendeBestilling.brukerIdent == brukerIdent &&
                eksisterendeBestilling.behandlingReferanse == behandlingReferanse &&
                eksisterendeBestilling.unikReferanse == unikReferanse &&
                eksisterendeBestilling.brevtype == brevtype &&
                eksisterendeBestilling.språk == språk &&
                eksisterendeBestilling.vedlegg.containsAll(vedlegg) &&
                vedlegg.containsAll(eksisterendeBestilling.vedlegg)
    }

    private fun leggTilJobb(bestilling: Brevbestilling) {
        val jobb =
            JobbInput(ProsesserBrevbestillingJobbUtfører)
                .medCallId()
                .forSak(bestilling.id.id)
                .medBestillingsreferanse(bestilling.referanse)

        jobbRepository.leggTil(jobb)
    }

    private fun validerOppdatering(referanse: BrevbestillingReferanse, oppdatertBrev: Brev) {
        val bestilling = brevbestillingRepository.hent(referanse)
        if (bestilling.status != Status.UNDER_ARBEID) {
            throw ValideringsfeilException("Forsøkte å oppdatere brev i bestilling med status=${bestilling.status}")
        }
        checkNotNull(bestilling.brev)
        if (bestilling.brev.ikkeRedigerbartInnhold() != oppdatertBrev.ikkeRedigerbartInnhold()) {
//            throw ValideringsfeilException("Forsøkte å oppdatere deler av brevet som ikke er redigerbart")
            log.warn("Forsøkte å oppdatere deler av brevet som ikke er redigerbart") // TODO midlertidig bare logging for testing
        }
    }

    private fun validerOppdaterBrevdata(
        bestilling: Brevbestilling,
    ) {
        valider(bestilling.status == Status.UNDER_ARBEID) {
            "Forsøkte å oppdatere brev i bestilling med status=${bestilling.status}"
        }
    }

    private fun Brevdata.oppdater(dto: BrevdataDto): Brevdata {
        return this.copy(
            delmaler = dto.delmaler.map { delmal -> Brevdata.Delmal(id = delmal.id) },
            valg = dto.valg.map { valg ->
                Brevdata.Valg(
                    id = valg.id,
                    key = valg.key,
                )
            },
            betingetTekst = dto.betingetTekst.map { tekst -> Brevdata.BetingetTekst(tekst.id) },
            fritekster = dto.fritekster.map { fritekst ->
                Brevdata.Fritekst(
                    parentId = fritekst.parentId,
                    key = fritekst.key,
                    fritekst = DefaultJsonMapper.fromJson(fritekst.fritekst)
                )
            },
        )
    }


    private fun trengerSignaturForAutomatiskFerdigstilling(brevtype: Brevtype): Boolean =
        when (brevtype) {
            Brevtype.AVSLAG_11_5 -> true
            else -> false
        }

    private fun validerAutomatiskeBrevSignaturer(
        brevtype: Brevtype,
        signaturer: List<SignaturGrunnlag>
    ) {
        if (trengerSignaturForAutomatiskFerdigstilling(brevtype)) {
            require(signaturer.isNotEmpty()) {
                "Må oppgi signaturer for automatisk ferdigstilling av brevtype $brevtype"
            }
        }
    }

    private fun validerMottakere(mottakere: List<Mottaker>) {
        valider(mottakere.isNotEmpty()) {
            "Mottakerliste kan ikke være tom"
        }

        validerUnikeMottakerIdenter(mottakere)

        mottakere.forEach { mottaker ->
            val harIdent = mottaker.ident != null && mottaker.identType != null

            val harNavnOgAdresse = mottaker.navnOgAdresse?.let {
                it.navn.isNotBlank()
                        && it.adresse.adresselinje1.isNotBlank()
                        && !it.adresse.postnummer.isNullOrBlank()
                        && !it.adresse.poststed.isNullOrBlank()
                        && it.adresse.landkode.isNotBlank()
            } ?: false

            valider(harIdent || harNavnOgAdresse) {
                "Mottaker må være oppgitt med enten ident og identType, eller navn og adresse."
            }
        }
    }

    private fun validerUnikeMottakerIdenter(mottakere: List<Mottaker>) {
        val identer = mottakere.mapNotNull { it.ident }
        valider(identer.size == identer.toSet().size) {
            "Flere mottakere kan ikke ha samme ident."
        }
    }
}
