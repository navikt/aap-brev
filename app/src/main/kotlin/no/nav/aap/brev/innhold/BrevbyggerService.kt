package no.nav.aap.brev.innhold

import no.nav.aap.brev.bestilling.Brevdata
import no.nav.aap.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.brev.bestilling.BrevbestillingRepository
import no.nav.aap.brev.feil.valider
import no.nav.aap.brev.bestilling.Brevmal
import no.nav.aap.brev.bestilling.Brevmal.BlockChildren
import no.nav.aap.brev.bestilling.Brevmal.DelmalValg
import no.nav.aap.brev.innhold.KjentKategori.HAR_FRADRAG_ANDRE_YTELSER
import no.nav.aap.brev.innhold.KjentKategori.HAR_REDUKSJON_ARBEIDSGIVER
import no.nav.aap.brev.innhold.KjentKategori.HAR_REFUSJONSKRAV_TJENESTEPENSJON
import no.nav.aap.brev.innhold.KjentKategori.HAR_REFUSJONSKRAV_NAVKONTOR
import no.nav.aap.brev.innhold.KjentKategori.HAR_SAMORDNING_ANDRE_YTELSER
import no.nav.aap.brev.innhold.KjentKategori.HAR_SAMORDNING_BARNEPENSJON
import no.nav.aap.brev.innhold.KjentKategori.HAR_SAMORDNING_UFØRE
import no.nav.aap.brev.innhold.KjentKategori.HAR_SYKESTIPEND
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import no.nav.aap.brev.kontrakt.Faktagrunnlag.AarsakTidspunktVurdering
import no.nav.aap.brev.kontrakt.Faktagrunnlag.AarsakTidspunktVurdering.AarsakBeregningstidspunkt
import no.nav.aap.brev.kontrakt.Faktagrunnlag.AarsakTidspunktVurdering.AarsakYtterligereNedsatt
import no.nav.aap.brev.kontrakt.Faktagrunnlag.ForholdTilAndreYtelser
import no.nav.aap.brev.kontrakt.Faktagrunnlag.GrunnlagBeregning
import no.nav.aap.brev.kontrakt.Faktagrunnlag.GrunnlagBeregning.BeregningsutfallKategori
import no.nav.aap.brev.kontrakt.Faktagrunnlag.TilkjentYtelse
import no.nav.aap.brev.kontrakt.Faktagrunnlag.YrkesskadeISøknadIkkeIRegister
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.miljo.Miljø
import org.slf4j.LoggerFactory
import java.math.BigDecimal
import kotlin.collections.filterIsInstance
import kotlin.collections.joinToString

class BrevbyggerService(
    val brevbestillingRepository: BrevbestillingRepository,
    val faktagrunnlagService: FaktagrunnlagService,
    val tabellerService: TabellerService
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    companion object {

        fun konstruer(connection: DBConnection): BrevbyggerService {
            return BrevbyggerService(
                BrevbestillingRepository.konstruer(connection),
                FaktagrunnlagService.konstruer(connection),
                TabellerService.konstruer()
            )
        }
    }

    fun lagreInitiellBrevdata(brevbestillingReferanse: BrevbestillingReferanse, faktagrunnlag: Set<Faktagrunnlag>) {
        val bestilling = brevbestillingRepository.hent(brevbestillingReferanse)

        val brevmal = checkNotNull(bestilling.brevmal?.tilBrevmal())


        if (Miljø.erDev()) {
            logger.info(
                "Init brevdata: faktagrunnlag count={}, typer={}",
                faktagrunnlag.size,
                faktagrunnlag.map { it::class.simpleName }
            )
        }

        val kategorier = utledKategorier(faktagrunnlag)
        val delmaler = utledValgteDelmaler(
            brevmal = brevmal,
            brevtype = bestilling.brevtype,
            kategorier = kategorier,
            faktagrunnlag = faktagrunnlag
        )
        val faktagrunnlagMedVerdi = utledFaktagrunnlagMedVerdi(faktagrunnlag, bestilling.språk)

        val tabeller = tabellerService.faktagrunnlagTilTabeller(faktagrunnlag, bestilling.språk)
        val valg = utledValg(brevmal, kategorier)
        val betingetTekst = utledBetingetTekst(brevmal, kategorier)

        val brevdata = Brevdata(
            delmaler = delmaler,
            faktagrunnlag = faktagrunnlagMedVerdi,
            tabeller = tabeller,
            valg = valg,
            betingetTekst = betingetTekst,
            fritekster = emptyList(),
            automatiskValgteDelmalIder = delmaler.map { it.id },
            automatiskValgteValg = valg,
        )

        brevbestillingRepository.oppdaterBrevdata(bestilling.id, brevdata)
    }

    private fun utledValgteDelmaler(
        brevmal: Brevmal, brevtype: Brevtype, kategorier: Set<KjentKategori>, faktagrunnlag: Set<Faktagrunnlag>
    ): List<Brevdata.Delmal> {
        val alleValgteDelmaler = mutableSetOf<String>()
        brevmal.delmaler
            .filter { it.obligatorisk }
            .forEach { delmalValg ->
                val delmalId = delmalValg.delmal._id
                alleValgteDelmaler.add(delmalId)
            }
        when (brevtype) {
            Brevtype.INNVILGELSE -> {
                brevmal.delmaler
                    .find { it.delmal._id == DelmalSpesifikasjon.ARBEIDSEVNE_OG_BEHOV.id }
                    ?.let { alleValgteDelmaler.add(it.delmal._id) }

                if (kategorier.any { it == KjentKategori.HAR_FRITAK_MELDEPLIKT || it == KjentKategori.HAR_IKKE_FRITAK_MELDEPLIKT }) {
                    brevmal.delmaler
                        .find { it.delmal._id == DelmalSpesifikasjon.FRITAK_MELDEPLIKT.id }
                        ?.let { alleValgteDelmaler.add(it.delmal._id) }
                }

                if (kategorier.any { it == KjentKategori.HAR_BARNETILLEGG || it == KjentKategori.HAR_BARN_UTEN_BARNETILLEGG }) {
                    brevmal.delmaler
                        .find { it.delmal._id == DelmalSpesifikasjon.BARNETILLEGG.id }
                        ?.let { alleValgteDelmaler.add(it.delmal._id) }
                }

                if (kategorier.any { it == KjentKategori.HAR_OPPGITT_YRKESSKADE_MEN_INGEN_REGISTRERT }) {
                    brevmal.delmaler
                        .find { it.delmal._id == DelmalSpesifikasjon.YRKESSKADE_FRA_SOKNAD_MEN_IKKE_I_REGISTER.id }
                        ?.let { alleValgteDelmaler.add(it.delmal._id) }
                }

                if (HAR_REFUSJONSKRAV_NAVKONTOR in kategorier) {
                    brevmal.delmaler
                        .find { it.delmal._id == DelmalSpesifikasjon.REFUSJONSKRAV.id }
                        ?.let { alleValgteDelmaler.add(it.delmal._id) }
                }

            }

            Brevtype.AVSLAG -> {
                brevmal.delmaler
                    .find { it.delmal._id == DelmalSpesifikasjon.AVSLAGSHJEMLER.id }
                    ?.let { alleValgteDelmaler.add(it.delmal._id) }
            }

            Brevtype.VEDTAK_11_18 -> {
                brevmal.delmaler
                    .find { it.delmal._id == DelmalSpesifikasjon.HELE_PERIODEN_MED_AAP.id }
                    ?.let { alleValgteDelmaler.add(it.delmal._id) }

                if (faktagrunnlag.any { it is Faktagrunnlag.HarPeriodeMed11_6 && it.verdi }) {
                    brevmal.delmaler
                        .find { it.delmal._id == DelmalSpesifikasjon.PERIODISERT_11_6.id }
                        ?.let { alleValgteDelmaler.add(it.delmal._id) }
                }
                if (faktagrunnlag.any { it is Faktagrunnlag.HarPeriodeMed11_18 && it.verdi }) {
                    brevmal.delmaler
                        .find { it.delmal._id == DelmalSpesifikasjon.PERIODISERT_11_18.id }
                        ?.let { alleValgteDelmaler.add(it.delmal._id) }
                }
                if (faktagrunnlag.any { it is Faktagrunnlag.Førstegangsbehandling && it.verdi }) {
                    val beregningsdelmaler = setOf(DelmalSpesifikasjon.BEREGNING_1.id, DelmalSpesifikasjon.BEREGNING_2.id)
                    brevmal.delmaler
                        .filter { it.delmal._id in beregningsdelmaler }
                        .mapTo(alleValgteDelmaler) { it.delmal._id }
                }
            }

            Brevtype.KLAGE_OPPRETTHOLDELSE -> {
                brevmal.delmaler
                    .find { it.delmal._id == DelmalSpesifikasjon.KLAGE_VIDERESENDT.id }
                    ?.let { alleValgteDelmaler.add(it.delmal._id) }
            }

            Brevtype.AVSLAG_11_5 -> {
                if (KjentKategori.HAR_OPPGITT_YRKESSKADE_MEN_INGEN_REGISTRERT in kategorier) {
                    brevmal.delmaler
                        .find {
                            it.delmal._id ==
                                    DelmalSpesifikasjon.AVSLAG_YRKESSKADE_FRA_SOKNAD_MEN_IKKE_I_REGISTER.id
                        }
                        ?.let { alleValgteDelmaler.add(it.delmal._id) }
                }
            }

            else -> {}
        }

        return alleValgteDelmaler.map { delmalId ->
            Brevdata.Delmal(id = delmalId)
        }
    }

    private fun utledFaktagrunnlagMedVerdi(
        faktagrunnlag: Set<Faktagrunnlag>,
        språk: Språk
    ): List<Brevdata.Faktagrunnlag> {
        val faktagrunnlagTekst = faktagrunnlagService.faktagrunnlagTilTekst(faktagrunnlag, språk)

        return faktagrunnlagTekst.entries.map { faktagrunnlag ->
            Brevdata.Faktagrunnlag(
                faktagrunnlag.key.name,
                faktagrunnlag.value
            )
        }
    }

    private fun utledKategorier(faktagrunnlag: Set<Faktagrunnlag>): Set<KjentKategori> {
        var kategorier = faktagrunnlag.flatMap { faktagrunnlag ->
            when (faktagrunnlag) {
                is Faktagrunnlag.FlerePerioderMed11_6Og11_18 -> {
                    buildSet {
                        leggTilHvis(KjentKategori.HAR_FLERE_PERIODER_MED_11_6_OG_11_18) { faktagrunnlag.verdi }
                    }
                }

                is TilkjentYtelse -> {
                    buildSet {
                        leggTilHvis(KjentKategori.HAR_BARNETILLEGG) {
                            (faktagrunnlag.barnetillegg ?: BigDecimal.ZERO) > BigDecimal.ZERO
                        }
                    }
                }

                is ForholdTilAndreYtelser -> {
                    buildSet {
                        leggTilHvis(HAR_FRADRAG_ANDRE_YTELSER) { faktagrunnlag.fradragAndreYtelser.isNotEmpty() }
                        leggTilHvis(HAR_REDUKSJON_ARBEIDSGIVER) { faktagrunnlag.reduksjonArbeidsgiver.isNotEmpty() }
                        leggTilHvis(HAR_REFUSJONSKRAV_TJENESTEPENSJON) { faktagrunnlag.refusjonskravTjenestepensjon != null }
                        leggTilHvis(HAR_REFUSJONSKRAV_NAVKONTOR) { faktagrunnlag.refusjonskravNavkontor != null }
                        leggTilHvis(HAR_SAMORDNING_ANDRE_YTELSER) { faktagrunnlag.samordningAndreYtelser.isNotEmpty() }
                        leggTilHvis(HAR_SAMORDNING_BARNEPENSJON) { faktagrunnlag.samordningBarnepensjon.isNotEmpty() }
                        leggTilHvis(HAR_SAMORDNING_UFØRE) { faktagrunnlag.samordningUføre.isNotEmpty() }
                        leggTilHvis(HAR_SYKESTIPEND) { faktagrunnlag.sykestipend.isNotEmpty() }
                    }
                }

                is GrunnlagBeregning -> {
                    buildSet {
                        when (faktagrunnlag.beregningsutfallKategori) {
                            BeregningsutfallKategori.SISTE_AAR -> add(KjentKategori.BEREGNINGSUTFALL_SISTE_AAR)
                            BeregningsutfallKategori.GJENNOMSNITT -> add(KjentKategori.BEREGNINGSUTFALL_GJENNOMSNITT)
                            BeregningsutfallKategori.MINSTESATS_OVER_25 -> add(KjentKategori.BEREGNINGSUTFALL_MINSTESATS_OVER_25)
                            BeregningsutfallKategori.MINSTESATS_UNDER_25 -> add(KjentKategori.BEREGNINGSUTFALL_MINSTESATS_UNDER_25)
                            BeregningsutfallKategori.INNTEKT_OVER_6G -> add(KjentKategori.BEREGNINGSUTFALL_INNTEKT_OVER_6G)
                            null -> Unit
                        }
                    }
                }

                is YrkesskadeISøknadIkkeIRegister -> {
                    buildSet {
                        leggTilHvis(KjentKategori.HAR_OPPGITT_YRKESSKADE_MEN_INGEN_REGISTRERT) { faktagrunnlag.verdi }
                    }
                }

                is Faktagrunnlag.FritakMeldepliktGrunnlag -> {
                    buildSet {
                        add(
                            if (faktagrunnlag.fritakMeldepliktGrunnlag.any { it.harFritak }) {
                                KjentKategori.HAR_FRITAK_MELDEPLIKT
                            } else {
                                KjentKategori.HAR_IKKE_FRITAK_MELDEPLIKT
                            }
                        )
                    }
                }

                is Faktagrunnlag.BarnUtenBarnetillegg -> {
                    if (faktagrunnlag.barn.isNotEmpty()) {
                        setOf(KjentKategori.HAR_BARN_UTEN_BARNETILLEGG)
                    } else {
                        emptySet()
                    }
                }

                is Faktagrunnlag.NavKontorKlagevurdering -> {
                    if (faktagrunnlag.begrunnelse.isNotBlank()) {
                       setOf(KjentKategori.HAR_NAV_KONTOR_KLAGE_VURDERING)
                    } else {
                        emptySet()
                    }
                }

                is Faktagrunnlag.NayKlagevurdering -> {
                    if (faktagrunnlag.begrunnelse.isNotBlank()) {
                        setOf(KjentKategori.HAR_NAY_KLAGE_VURDERING)
                    } else {
                        emptySet()
                    }
                }

                is Faktagrunnlag.Klage -> buildSet {
                    leggTilHvis(KjentKategori.HAR_NAV_KONTOR_KLAGE_VURDERING) {
                        faktagrunnlag.navKontorVurdering?.isNotBlank() == true
                    }
                    leggTilHvis(KjentKategori.HAR_NAY_KLAGE_VURDERING) {
                        faktagrunnlag.nayVurdering?.isNotBlank() == true
                    }
                }

                is AarsakTidspunktVurdering -> {
                    val årsak = buildSet {
                        when (faktagrunnlag.aarsakBeregningsTidspunktVurdering) {
                            AarsakBeregningstidspunkt.SEKSTEN_AAR_SOM_BEREGNINGSTIDSPUNKT -> add(KjentKategori.AARSAK_BEREGNINGSTIDSPUNKT_SEKSTEN_ÅR_SOM_BEREGNINGSTIDSPUNKT)
                            AarsakBeregningstidspunkt.UFOERETIDSPUNKT -> add(KjentKategori.AARSAK_BEREGNINGSTIDSPUNKT_UFØRETIDSPUNKT)
                            AarsakBeregningstidspunkt.SYKEMELDINGSDATO -> add(KjentKategori.AARSAK_BEREGNINGSTIDSPUNKT_SYKEMELDINGSDATO)
                            AarsakBeregningstidspunkt.HENVIST_TIL_BEHANDLING -> add(KjentKategori.AARSAK_BEREGNINGSTIDSPUNKT_HENVIST_TIL_BEHANDLING)
                            AarsakBeregningstidspunkt.DATO_PAA_LEGEERKLAERING -> add(KjentKategori.AARSAK_BEREGNINGSTIDSPUNKT_DATO_PAA_LEGEERKLÆRING)
                            AarsakBeregningstidspunkt.KRAVDATO -> add(KjentKategori.AARSAK_BEREGNINGSTIDSPUNKT_KRAVDATO)
                            AarsakBeregningstidspunkt.ANNET, null -> {}
                        }
                    }
                    val nedsatt = buildSet {
                        when (faktagrunnlag.aarsakYtterligereNedsattTidspunktVurdering) {
                            AarsakYtterligereNedsatt.UFOERETIDSPUNKT -> add(KjentKategori.AARSAK_YTTERLIGERE_NEDSATT_UFOERETIDSPUNKT)
                            AarsakYtterligereNedsatt.YTTERLIGERE_NEDSATT -> add(KjentKategori.AARSAK_YTTERLIGERE_NEDSATT_YTTERLIGERE_NEDSATT)
                            AarsakYtterligereNedsatt.OKT_UFOEREGRAD -> add(KjentKategori.AARSAK_YTTERLIGERE_NEDSATT_OKT_UFOEREGRAD)
                            AarsakYtterligereNedsatt.IKKE_BETYDNING_IKKE_RELEVANT -> add(KjentKategori.AARSAK_YTTERLIGERE_NEDSATT_IKKE_BETYDNING_IKKE_RELEVANT)
                            AarsakYtterligereNedsatt.ANNET, null -> {}
                        }
                    }

                    årsak + nedsatt
                }

                is Faktagrunnlag.AvslagAarsak -> when (faktagrunnlag.aarsak) {
                    Faktagrunnlag.AvslagsHjemmel.AVSLAG_11_2 -> setOf(KjentKategori.AVSLAGSHJEMMEL_11_2)
                    Faktagrunnlag.AvslagsHjemmel.AVSLAG_11_3 -> setOf(KjentKategori.AVSLAGSHJEMMEL_11_3)
                    Faktagrunnlag.AvslagsHjemmel.AVSLAG_11_4 -> setOf(KjentKategori.AVSLAGSHJEMMEL_11_4)
                }


                else -> {
                    emptySet()
                }
            }
        }.toSet()


        kategorier = kategorier + KjentKategori.ARBEIDSEVNE_OG_BEHOV_FOR_BISTAND
        return if (Miljø.erDev()) kategorier + KjentKategori.HAR_YRKESSKADE else kategorier
    }

    private fun MutableSet<KjentKategori>.leggTilHvis(kategori: KjentKategori, predikat: () -> Boolean) {
        if (predikat()) {
            add(kategori)
        }
    }

    private fun utledValg(brevmal: Brevmal, kategorier: Set<KjentKategori>): List<Brevdata.Valg> {
        return brevmal.delmaler.flatMap { delmalValg ->
            delmalValg.delmal.teksteditor.filterIsInstance<Brevmal.TeksteditorElement.Valg>()
                .mapNotNull { valg ->
                    val forhåndsvalgt =
                        valg.valg.alternativer.filterIsInstance<Brevmal.ValgAlternativ.KategorisertTekst>()
                            .find { valgAlternativ ->
                                kategorier.map { it.name }.contains(valgAlternativ.kategori?.tekniskNavn)
                            } ?: return@mapNotNull null
                    Brevdata.Valg(
                        id = valg.valg._id,
                        key = forhåndsvalgt._key,
                    )
                }
        }
    }

    private fun utledBetingetTekst(brevmal: Brevmal, kategorier: Set<KjentKategori>): List<Brevdata.BetingetTekst> {
        return brevmal.delmaler.flatMap { valgtDelmal ->
            valgtDelmal.delmal.teksteditor.filterIsInstance<Brevmal.TeksteditorElement.BetingetTekst>()
                .mapNotNull { betingetTekst ->
                    if (betingetTekst.kategorier.orEmpty().map { it.tekniskNavn }
                            .intersect(kategorier.map { it.name }.toSet())
                            .isNotEmpty()
                    ) {
                        Brevdata.BetingetTekst(betingetTekst.tekst._id)
                    } else {
                        null
                    }
                }
        }
    }

    fun validerAutomatiskFerdigstilling(brevbestillingReferanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hent(brevbestillingReferanse)
        val brevmal = checkNotNull(bestilling.brevmal).tilBrevmal()

        val feilmelding =
            "Kan ikke automatisk ferdigstille brevbestilling"

        val brevdata = checkNotNull(bestilling.brevdata) {
            "$feilmelding: Mangler brevdata."
        }

        valider(brevmal.kanSendesAutomatisk) {
            "$feilmelding: Brevmal er ikke konfigurert til at brevet kan sendes automatisk."
        }

        val valgteDelmalIder = brevdata.delmaler.map { it.id }.toSet()
        val manglendeObligatoriskeDelmaler = brevmal.delmaler
            .filter { it.obligatorisk && it.delmal._id !in valgteDelmalIder }

        valider(manglendeObligatoriskeDelmaler.isEmpty()) {
            "$feilmelding: Mangler obligatoriske delmaler med id ${
                manglendeObligatoriskeDelmaler.joinToString { it.delmal._id }
            }."
        }

        val valgteDelmaler = brevmal.delmaler
            .filter { it.delmal._id in valgteDelmalIder }

        validerFaktagrunnlag(valgteDelmaler, brevdata, feilmelding)

        val alleTeksteditorElementer = valgteDelmaler.flatMap { it.delmal.teksteditor }

        valider(alleTeksteditorElementer.filterIsInstance<Brevmal.TeksteditorElement.Valg>().isEmpty()) {
            "$feilmelding: Det er delmaler som inneholder valg."
        }

        valider(alleTeksteditorElementer.filterIsInstance<Brevmal.TeksteditorElement.Fritekst>().isEmpty()) {
            "$feilmelding: Det er delmaler som inneholder fritekst."
        }

        valider(alleTeksteditorElementer.filterIsInstance<Brevmal.TeksteditorElement.BetingetTekst>().isEmpty()) {
            "$feilmelding: Det er delmaler som inneholder betinget tekst."
        }

    }

    fun validerFerdigstilling(brevbestillingReferanse: BrevbestillingReferanse) {
        val bestilling = brevbestillingRepository.hent(brevbestillingReferanse)
        val brevmal = bestilling.brevmal?.tilBrevmal()
        val brevdata = bestilling.brevdata

        checkNotNull(brevmal)
        checkNotNull(brevdata)

        val feilmelding =
            "Kan ikke ferdigstille brevbestilling med referanse=${bestilling.referanse.referanse}. Validering av brevinnhold feilet"

        val valgteDelmaler =
            brevmal.delmaler.filter { delmal -> brevdata.delmaler.map { it.id }.contains(delmal.delmal._id) }

        val manglendeDelmaler = brevmal.delmaler.filter { it.obligatorisk }
            .filterNot { delmal -> brevdata.delmaler.map { it.id }.contains(delmal.delmal._id) }

        valider(manglendeDelmaler.isEmpty()) {
            "$feilmelding: Mangler obligatoriske delmaler med id ${manglendeDelmaler.joinToString(separator = ",") { it.delmal._id }}."
        }

        valgteDelmaler.forEach { delmalValg ->
            val manglendeFritekster = delmalValg.delmal.teksteditor
                .filterIsInstance<Brevmal.TeksteditorElement.Fritekst>()
                .filterNot { brevdata.fritekster.map { it.key }.contains(it._key) }
            valider(manglendeFritekster.isEmpty()) {
                "$feilmelding: Mangler fritekst(er) med key ${
                    manglendeFritekster.joinToString(
                        transform = { it._key },
                        separator = ","
                    )
                } for delmal med id ${delmalValg.delmal._id}."
            }
        }
        validerFaktagrunnlag(brevmal.delmaler, brevdata, feilmelding)

        val manglendeValg =
            valgteDelmaler
                .flatMap { it.delmal.teksteditor.filterIsInstance<Brevmal.TeksteditorElement.Valg>() }
                .filter { it.obligatorisk }
                .filterNot { valg ->
                    brevdata.valg.map { it.id }.contains(valg.valg._id)
                }
        valider(manglendeValg.isEmpty()) {
            "$feilmelding: Obligatorisk(e) valg med id ${
                manglendeValg.joinToString(
                    separator = ",",
                    transform = { it.valg._id })
            } er ikke valgt."
        }
    }

    private fun validerFaktagrunnlag(
        delmaler: List<DelmalValg>,
        brevdata: Brevdata?,
        feilmelding: String
    ) {
        val påkrevdeFaktagrunnlag = finnAllePåkrevdeFaktagrunnlag(delmaler, brevdata)
        val faktagrunnlagData = brevdata?.faktagrunnlag ?: emptyList()
        val manglendeFaktagrunnlag = påkrevdeFaktagrunnlag.filterNot { påkrevdFaktagrunnlag ->
            faktagrunnlagData.map { it.tekniskNavn }.contains(påkrevdFaktagrunnlag)
        }

        valider(manglendeFaktagrunnlag.isEmpty()) {
            "$feilmelding: Mangler faktagrunnlag for ${manglendeFaktagrunnlag.joinToString(separator = ",")}."
        }
    }

    private fun finnAllePåkrevdeFaktagrunnlag(delmaler: List<DelmalValg>, brevdata: Brevdata?): List<String> {
        val valgteDelmaler = brevdata?.delmaler ?: emptyList()
        val relevanteDelmaler =
            delmaler.filter { delmal -> valgteDelmaler.map { it.id }.contains(delmal.delmal._id) }
        return relevanteDelmaler.flatMap { valgtDelmal ->
            valgtDelmal.delmal.teksteditor.flatMap { teksteditorElement ->
                when (teksteditorElement) {
                    is Brevmal.TeksteditorElement.Block -> {
                        filtrerFaktagrunnlag(teksteditorElement)
                    }

                    is Brevmal.TeksteditorElement.BetingetTekst -> {
                        teksteditorElement.tekst.teksteditor
                            .filterIsInstance<Brevmal.TeksteditorElement.Block>()
                            .flatMap { filtrerFaktagrunnlag(it) }
                    }

                    is Brevmal.TeksteditorElement.Valg -> {
                        val valgData = brevdata?.valg?.find { it.id == teksteditorElement.valg._id }
                        if (valgData != null) {
                            teksteditorElement.valg.alternativer
                                .filterIsInstance<Brevmal.ValgAlternativ.KategorisertTekst>()
                                .find { it._key == valgData.key }
                                ?.tekst?.teksteditor
                                ?.filterIsInstance<Brevmal.TeksteditorElement.Block>()
                                ?.flatMap { filtrerFaktagrunnlag(it) } ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }

                    is Brevmal.TeksteditorElement.Fritekst -> {
                        emptyList()
                    }

                    is Brevmal.TeksteditorElement.Tabell -> {
                        emptyList()
                    }
                }
            }
        }
    }

    private fun filtrerFaktagrunnlag(block: Brevmal.TeksteditorElement.Block): List<String> {
        return block.children.filterIsInstance<BlockChildren.Faktagrunnlag>()
            .map { it.tekniskNavn }
    }

}
