package no.nav.aap.brev.innhold

import no.nav.aap.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.brev.bestilling.BrevbestillingRepository
import no.nav.aap.brev.kontrakt.BlokkInnhold
import no.nav.aap.brev.kontrakt.BlokkInnhold.FormattertTekst
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.util.NumberUtils.formater
import no.nav.aap.brev.util.TimeUtils.formaterFullLengde
import no.nav.aap.komponenter.dbconnect.DBConnection
import org.slf4j.LoggerFactory
import java.time.LocalDate
import kotlin.collections.joinToString

/**
 * Fyller inn inline tekst-verdier i brevet ved å erstatte [no.nav.aap.brev.kontrakt.BlokkInnhold.Faktagrunnlag]-placeholders
 * fra Sanity med formaterte verdier fra faktagrunnlag-input.
 *
 * For faktagrunnlag som skal vises som tabeller, se [TabellerService].
 */
class FaktagrunnlagService(
    private val brevbestillingRepository: BrevbestillingRepository,
) {
    companion object {
        fun konstruer(connection: DBConnection): FaktagrunnlagService {
            return FaktagrunnlagService(
                BrevbestillingRepository.konstruer(connection),
            )
        }
    }

    private val log = LoggerFactory.getLogger(this::class.java)

    fun fyllInnFaktagrunnlag(brevbestillingReferanse: BrevbestillingReferanse, faktagrunnlag: Set<Faktagrunnlag>) {
        val bestilling = brevbestillingRepository.hent(brevbestillingReferanse)
        val brev = checkNotNull(bestilling.brev)

        val faktagrunnlagTekst = faktagrunnlagTilTekst(faktagrunnlag, bestilling.språk)
        val oppdatertBrev = brev.endreBlokkInnhold { erstattFaktagrunnlagMedTekst(it, faktagrunnlagTekst) }

        brevbestillingRepository.oppdaterBrev(bestilling.referanse, oppdatertBrev)
    }

    private fun erstattFaktagrunnlagMedTekst(
        blokkInnhold: BlokkInnhold,
        faktagrunnlagTekst: Map<KjentFaktagrunnlag, String>,
    ): BlokkInnhold = when (blokkInnhold) {
        is BlokkInnhold.FormattertTekst -> blokkInnhold
        is BlokkInnhold.Faktagrunnlag -> blokkInnhold.kjentFaktagrunnlag()?.let { faktagrunnlagTekst[it] }
            ?.let { blokkInnhold.tilFormattertTekst(it) } ?: blokkInnhold
    }


    fun faktagrunnlagTilTekst(
        alleFaktagrunnlag: Set<Faktagrunnlag>, språk: Språk
    ): Map<KjentFaktagrunnlag, String> {
        return buildMap {
            alleFaktagrunnlag.forEach { faktagrunnlag ->
                when (faktagrunnlag) {


                    is Faktagrunnlag.AapFomDato -> put(
                        KjentFaktagrunnlag.AAP_FOM_DATO,
                        faktagrunnlag.dato.formaterFullLengde(språk)
                    )

                    is Faktagrunnlag.UtvidetAapFomDato -> put(
                        KjentFaktagrunnlag.UTVIDET_AAP_FOM_DATO,
                        faktagrunnlag.dato.formaterFullLengde(språk)
                    )

                    is Faktagrunnlag.KravdatoUføretrygd -> {
                        put(
                            KjentFaktagrunnlag.KRAVDATO_UFORETRYGD,
                            faktagrunnlag.dato.formaterFullLengde(språk)
                        )
                        put(
                            KjentFaktagrunnlag.KRAVDATO_UFORETRYGD_PLUSS_8_MND_MINUS_EN_DAG,
                            faktagrunnlag.dato.plusMonths(8).minusDays(1).formaterFullLengde(språk)
                        )
                        put(
                            KjentFaktagrunnlag.AAP_TOM_DATO,
                            faktagrunnlag.dato.minusDays(1).formaterFullLengde(språk)
                        )
                    }

                    is Faktagrunnlag.SisteDagMedYtelse -> put(
                        KjentFaktagrunnlag.SISTE_DAG_MED_YTELSE,
                        faktagrunnlag.dato.formaterFullLengde(språk)
                    )

                    is Faktagrunnlag.DatoAvklartForJobbsøk -> put(
                        KjentFaktagrunnlag.DATO_AVKLART_FOR_JOBBSOK,
                        faktagrunnlag.dato.formaterFullLengde(språk)
                    )

                    is Faktagrunnlag.FristDato11_7 -> put(
                        KjentFaktagrunnlag.FRIST_DATO_11_7,
                        faktagrunnlag.frist.formaterFullLengde(språk)
                    )

                    is Faktagrunnlag.GrunnlagBeregning -> {
                        faktagrunnlag.beregningstidspunkt?.let { beregningstidspunkt ->
                            put(KjentFaktagrunnlag.BEREGNINGSTIDSPUNKT, beregningstidspunkt.formaterFullLengde(språk))
                        }
                        faktagrunnlag.beregningsgrunnlag?.let { beregningsgrunnlag ->
                            put(KjentFaktagrunnlag.BEREGNINGSGRUNNLAG, beregningsgrunnlag.formater(språk))
                        }

                        val inntekterPerÅr = faktagrunnlag.inntekterPerÅr.sortedBy { it.år }
                        inntekterPerÅr.getOrNull(0)?.let {
                            put(KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_1_AARSTALL, it.år.toString())
                            put(KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_1_INNTEKT, it.inntekt.formater(språk))
                        }
                        inntekterPerÅr.getOrNull(1)?.let {
                            put(KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_2_AARSTALL, it.år.toString())
                            put(KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_2_INNTEKT, it.inntekt.formater(språk))
                        }
                        inntekterPerÅr.getOrNull(2)?.let {
                            put(KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_3_AARSTALL, it.år.toString())
                            put(KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_3_INNTEKT, it.inntekt.formater(språk))
                        }
                    }

                    is Faktagrunnlag.TilkjentYtelse -> {
                        faktagrunnlag.dagsats?.let { dagsats ->
                            put(KjentFaktagrunnlag.DAGSATS, dagsats.formater(språk))
                        }
                        faktagrunnlag.gradertDagsats?.let { gradertDagsats ->
                            put(
                                KjentFaktagrunnlag.GRADERT_DAGSATS, gradertDagsats.formater(språk)
                            )
                        }
                        faktagrunnlag.barnetilleggSats?.let { barnetilleggSats ->
                            put(
                                KjentFaktagrunnlag.BARNETILLEGG_SATS, barnetilleggSats.formater(språk)
                            )
                        }
                        faktagrunnlag.gradertBarnetillegg?.let { gradertBarnetillegg ->
                            put(
                                KjentFaktagrunnlag.GRADERT_BARNETILLEGG, gradertBarnetillegg.formater(språk)
                            )
                        }
                        faktagrunnlag.gradertDagsatsInkludertBarnetillegg?.let { gradertDagsatsInkludertBarnetillegg ->
                            put(
                                KjentFaktagrunnlag.GRADERT_DAGSATS_INKLUDERT_BARNETILLEGG,
                                gradertDagsatsInkludertBarnetillegg.formater(språk)
                            )
                        }
                        faktagrunnlag.barnetillegg?.let { barnetillegg ->
                            put(
                                KjentFaktagrunnlag.BARNETILLEGG, barnetillegg.formater(språk)
                            )
                        }
                        faktagrunnlag.antallBarn?.let { antallBarn ->
                            put(
                                KjentFaktagrunnlag.ANTALL_BARN, antallBarn.toString()
                            )
                        }
                        faktagrunnlag.minsteÅrligYtelse?.let { minsteÅrligYtelse ->
                            put(
                                KjentFaktagrunnlag.MINSTE_AARLIG_YTELSE, minsteÅrligYtelse.formater(språk)
                            )
                        }
                        faktagrunnlag.minsteÅrligYtelseUnder25?.let { minsteÅrligYtelseUnder25 ->
                            put(
                                KjentFaktagrunnlag.MINSTE_AARLIG_YTELSE_UNDER_25AAR,
                                minsteÅrligYtelseUnder25.formater(språk)
                            )
                        }
                        faktagrunnlag.årligYtelse?.let { årligYtelse ->
                            put(
                                KjentFaktagrunnlag.AARLIG_YTELSE, årligYtelse.formater(språk)
                            )
                        }
                    }

                    is Faktagrunnlag.Sykdomsvurdering -> {
                        put(KjentFaktagrunnlag.SYKDOMSVURDERING, faktagrunnlag.begrunnelse)
                    }

                    is Faktagrunnlag.ForholdTilAndreYtelser -> {
                        faktagrunnlag.refusjonskravTjenestepensjon?.let {
                            put(
                                KjentFaktagrunnlag.REFUSJONSKRAV_TJENESTEPENSJON,
                                refusjonskravTjenestepensjonTekst(it, språk)
                            )
                        }
                        faktagrunnlag.refusjonskravNavkontor?.let {
                            put(
                                KjentFaktagrunnlag.REFUSJONSKRAV_NAVKONTOR,
                                refusjonskravNavkontorTekst(it, språk)
                            )
                        }
                    }

                    is Faktagrunnlag.YrkesskadeBeregning -> {
                        faktagrunnlag.andelAvNedsettelseSomSkyldesYrkesskade?.let { andel ->
                            put(KjentFaktagrunnlag.YRKESSKADE_ANDEL_AV_NEDSETTELSEN, "$andel")
                        }

                    }

                    is Faktagrunnlag.BarnUtenBarnetillegg -> {
                        put(
                            KjentFaktagrunnlag.ANTALL_BARN_UTEN_BARNETILLEGG,
                            faktagrunnlag.barn.count { !it.harForeldreAnsvar }.toString()
                        )
                    }

                    is Faktagrunnlag.FritakMeldepliktGrunnlag -> {
                        if (faktagrunnlag.fritakMeldepliktGrunnlag.any { it.harFritak }) {
                            put(
                                KjentFaktagrunnlag.FRITAK_MELDEPLIKT_PERIODER,
                                perioderForMeldepliktFritak(faktagrunnlag, språk)
                            )
                            put(
                                KjentFaktagrunnlag.FRITAK_MELDEPLIKT, //TODO FJERN
                                perioderForMeldepliktFritak(faktagrunnlag, språk)
                            )
                        }
                    }

                    is Faktagrunnlag.InnvilgetUføretrygd -> {
                        put(
                            KjentFaktagrunnlag.INNVILGET_UFØRETRYGD_VIRKNINGSTIDSPUNKT,
                            faktagrunnlag.virkningsTidspunkt.formaterFullLengde(språk)
                        )
                    }

                    is Faktagrunnlag.Dødsfall -> {
                        put(
                            KjentFaktagrunnlag.DODSFALL_DODSDATO,
                            faktagrunnlag.dødsdato.plusDays(1).formaterFullLengde(språk)
                        )
                        put(
                            KjentFaktagrunnlag.DODSFALL_NAVN,
                            faktagrunnlag.navn
                        )
                    }

                    is Faktagrunnlag.Klage -> {
                        put(
                            KjentFaktagrunnlag.PAKLAGET_VEDTAKSDATO,
                            faktagrunnlag.påklagetVedtaksdato?.formaterFullLengde(språk) ?: "Ukjent dato"
                        )
                        put(
                            KjentFaktagrunnlag.KLAGEDATO,
                            faktagrunnlag.klagedato.formaterFullLengde(språk)
                        )
                        faktagrunnlag.navKontorVurdering
                            ?.takeIf { it.isNotBlank() }
                            ?.let { put(KjentFaktagrunnlag.NAV_KONTOR_KLAGE_VURDERING, it) }

                        faktagrunnlag.nayVurdering
                            ?.takeIf { it.isNotBlank() }
                            ?.let { put(KjentFaktagrunnlag.NAY_KLAGE_VURDERING, it) }
                    }

                    is Faktagrunnlag.SøknadUtenlandsopphold -> {
                        put(
                            KjentFaktagrunnlag.UTENLANDSOPPHOLD_SOKNADSDATO,
                            faktagrunnlag.søknadsdato.formaterFullLengde(språk)
                        )
                        put(
                            KjentFaktagrunnlag.UTENLANDSOPPHOLD_FOM,
                            faktagrunnlag.fraOgMed.formaterFullLengde(språk)
                        )
                        put(
                            KjentFaktagrunnlag.UTENLANDSOPPHOLD_TOM,
                            faktagrunnlag.tilOgMed.formaterFullLengde(språk)
                        )
                        if (faktagrunnlag.land.isBlank()) {
                            remove(KjentFaktagrunnlag.UTENLANDSOPPHOLD_LAND)
                        } else {
                            put(KjentFaktagrunnlag.UTENLANDSOPPHOLD_LAND, faktagrunnlag.land)
                        }
                    }

                    is Faktagrunnlag.NavKontorKlagevurdering -> {
                        put(
                            KjentFaktagrunnlag.NAV_KONTOR_KLAGE_VURDERING,
                            faktagrunnlag.begrunnelse
                        )
                    }

                    is Faktagrunnlag.NayKlagevurdering -> {
                        put(
                            KjentFaktagrunnlag.NAY_KLAGE_VURDERING,
                            faktagrunnlag.begrunnelse
                        )
                    }

                    is Faktagrunnlag.GrunnlagAndreYtelser -> {
                        put(
                            KjentFaktagrunnlag.SYKEPENGEGRUNNLAG_OVER_2G,
                            if (faktagrunnlag.sykepengeGrunnlagOver2G) "Ja" else "Nei"
                        )
                        put(
                            KjentFaktagrunnlag.YTELSETYPE,
                            faktagrunnlag.ytelseType
                        )
                        put(
                            KjentFaktagrunnlag.YTELSE_TOM,
                            faktagrunnlag.ytelseTom.formaterFullLengde(språk)
                        )
                    }

                    else -> {}
                }
            }
        }
    }

    private fun perioderForMeldepliktFritak(
        faktagrunnlag: Faktagrunnlag.FritakMeldepliktGrunnlag,
        språk: Språk
    ): String = faktagrunnlag.fritakMeldepliktGrunnlag.filter { it.harFritak }
        .joinToString(separator = "\n") {
            if (it.tilDato != null) {
                "${it.fraDato.formaterFullLengde(språk)} til ${it.tilDato!!.formaterFullLengde(språk)}"
            } else {
                "${it.fraDato.formaterFullLengde(språk)}"
            }
        }

    private fun MutableMap<KjentFaktagrunnlag, String>.putHvisIkkeTom(
        key: KjentFaktagrunnlag, verdier: List<String>
    ) {
        if (verdier.isNotEmpty()) {
            put(key, verdier.joinToString(separator = "\n"))
        }
    }

    private fun periodeTilTekst(fraOgMed: LocalDate?, tilOgMed: LocalDate?, språk: Språk): String {
        return if (fraOgMed != null && tilOgMed != null) {
            "${fraOgMed.formaterFullLengde(språk)} - ${tilOgMed.formaterFullLengde(språk)}"
        } else if (fraOgMed != null) {
            "fra og med ${fraOgMed.formaterFullLengde(språk)}"
        } else if (tilOgMed != null) {
            "til og med ${tilOgMed.formaterFullLengde(språk)}"
        } else {
            ""
        }
    }

    private fun refusjonskravTjenestepensjonTekst(
        refusjonskravTjenestepensjon: Faktagrunnlag.ForholdTilAndreYtelser.RefusjonskravTjenestepensjon, språk: Språk
    ): String {
        return periodeTilTekst(
            refusjonskravTjenestepensjon.fraOgMed,
            refusjonskravTjenestepensjon.tilOgMed,
            språk
        )
    }

    private fun refusjonskravNavkontorTekst(
        refusjonskravNavkontor: Faktagrunnlag.ForholdTilAndreYtelser.RefusjonskravNavkontor,
        språk: Språk
    ): String {
        return periodeTilTekst(
            refusjonskravNavkontor.fraOgMed,
            refusjonskravNavkontor.tilOgMed,
            språk
        )
    }

    private fun fritakMeldepliktTekst(
        fritakMeldepliktListe: List<Faktagrunnlag.FritakMeldepliktGrunnlag.FritakMeldepliktVurdering>, språk: Språk
    ): String {
        return fritakMeldepliktListe.joinToString(separator = "\n") { fritakMeldeplikt ->
            "Bruker har fritak fra meldeplikt: ${if (fritakMeldeplikt.harFritak) "Ja" else "Nei"}, " + periodeTilTekst(
                fritakMeldeplikt.fraDato,
                fritakMeldeplikt.tilDato,
                språk
            )
        }
    }

    private fun BlokkInnhold.Faktagrunnlag.tilFormattertTekst(tekst: String): FormattertTekst {
        return FormattertTekst(
            id = id, tekst = tekst, formattering = emptyList()
        )
    }
}
