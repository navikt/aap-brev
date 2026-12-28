package no.nav.aap.brev.kontrakt

import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.fasterxml.jackson.annotation.JsonTypeName
import com.fasterxml.jackson.annotation.JsonValue
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Year

public const val FAKTAGRUNNLAG_TYPE_AAP_FOM_DATO: String = "AAP_FOM_DATO"
public const val FAKTAGRUNNLAG_TYPE_KRAVDATO_UFORETRYGD: String = "KRAVDATO_UFORETRYGD"
public const val FAKTAGRUNNLAG_TYPE_SISTE_DAG_MED_YTELSE: String = "SISTE_DAG_MED_YTELSE"
public const val FAKTAGRUNNLAG_TYPE_DATO_AVKLART_FOR_JOBBSOK: String = "DATO_AVKLART_FOR_JOBBSOK"
public const val FAKTAGRUNNLAG_TYPE_UTVIDET_AAP_FOM_DATO: String = "UTVIDET_AAP_FOM_DATO"
public const val FAKTAGRUNNLAG_TYPE_FRIST_DATO_11_7: String = "FRIST_DATO_11_7"
public const val FAKTAGRUNNLAG_TYPE_GRUNNLAG_BEREGNING: String = "GRUNNLAG_BEREGNING"
public const val FAKTAGRUNNLAG_TYPE_TILKJENT_YTELSE: String = "TILKJENT_YTELSE"
public const val FAKTAGRUNNLAG_TYPE_SYKDOMSVURDERING: String = "SYKDOMSVURDERING"
public const val FAKTAGRUNNLAG_TYPE_FORHOLD_TIL_ANDRE_YTELSER: String = "FORHOLD_TIL_ANDRE_YTELSER"
public const val FAKTAGRUNNLAG_TYPE_YRKESSKADE_BEREGNING: String = "YRKESSKADE_BEREGNING"
public const val FAKTAGRUNNLAG_TYPE_FRITAK_MELDEPLIKT: String = "FRITAK_MELDEPLIKT"
public const val FAKTAGRUNNLAG_TYPE_YRKESSKADE_I_SOKNAD_IKKE_I_REGISTER: String = "YRKESSKADE_I_SOKNAD_IKKE_I_REGISTER"
public const val FAKTAGRUNNLAG_TYPE_BARN_UTEN_BARNETILLEGG: String = "BARN_UTEN_BARNETILLEGG"
public const val FAKTAGRUNNLAG_TYPE_INNVILGET_UFORETRYGD: String = "INNVILGET_UFORETRYGD"
public const val FAKTAGRUNNLAG_TYPE_TIDSPUNKT_VURDERING: String = "TIDSPUNKT_VURDERING"
public const val FAKTAGRUNNLAG_TYPE_GRUNNLAG_ANDRE_YTELSER: String = "SYKEPENGEGRUNNLAG"
public const val FAKTAGRUNNLAG_TYPE_DODSFALL: String = "DODSFALL"
public const val FAKTAGRUNNLAG_AVSLAG_AARSAK: String = "AVSLAG_AARSAK"
public const val FAKTAGRUNNLAG_TYPE_NAV_KONTOR_KLAGE_VURDERING: String = "NAV_KONTOR_KLAGE_VURDERING"
public const val FAKTAGRUNNLAG_TYPE_NAY_KLAGE_VURDERING: String = "NAY_KLAGE_VURDERING"
public const val FAKTAGRUNNLAG_TYPE_KLAGE: String = "KLAGE"
public const val FAKTAGRUNNLAG_TYPE_FLERE_PERIODER_MED_11_6_OG_11_18: String = "FLERE_PERIODER_MED_11_6_OG_11_18"
public const val FAKTAGRUNNLAG_TYPE_HAR_PERIODE_MED_11_6: String = "HAR_PERIODE_MED_11_6"
public const val FAKTAGRUNNLAG_TYPE_HAR_PERIODE_MED_11_18: String = "HAR_PERIODE_MED_11_18"
public const val FAKTAGRUNNLAG_TYPE_FORSTEGANGSBEHANDLING: String = "FORSTEGANGSBEHANDLING"
public const val FAKTAGRUNNLAG_TYPE_SOKNAD_UTENLANDSOPPHOLD: String = "SOKNAD_UTENLANDSOPPHOLD"

public enum class FaktagrunnlagType(@JsonValue public val verdi: String) {
    AAP_FOM_DATO(FAKTAGRUNNLAG_TYPE_AAP_FOM_DATO),
    KRAVDATO_UFORETRYGD(FAKTAGRUNNLAG_TYPE_KRAVDATO_UFORETRYGD),
    SISTE_DAG_MED_YTELSE(FAKTAGRUNNLAG_TYPE_SISTE_DAG_MED_YTELSE),
    DATO_AVKLART_FOR_JOBBSOK(FAKTAGRUNNLAG_TYPE_DATO_AVKLART_FOR_JOBBSOK),
    UTVIDET_AAP_FOM_DATO(FAKTAGRUNNLAG_TYPE_UTVIDET_AAP_FOM_DATO),
    FRIST_DATO_11_7(FAKTAGRUNNLAG_TYPE_FRIST_DATO_11_7),
    GRUNNLAG_BEREGNING(FAKTAGRUNNLAG_TYPE_GRUNNLAG_BEREGNING),
    TILKJENT_YTELSE(FAKTAGRUNNLAG_TYPE_TILKJENT_YTELSE),
    SYKDOMSVURDERING(FAKTAGRUNNLAG_TYPE_SYKDOMSVURDERING),
    FORHOLD_TIL_ANDRE_YTELSER(FAKTAGRUNNLAG_TYPE_FORHOLD_TIL_ANDRE_YTELSER),
    YRKESSKADE_BEREGNING(FAKTAGRUNNLAG_TYPE_YRKESSKADE_BEREGNING),
    BARN_UTEN_BARNETILLEGG(FAKTAGRUNNLAG_TYPE_BARN_UTEN_BARNETILLEGG),
    YRKESSKADE_I_SOKNAD_IKKE_I_REGISTER(FAKTAGRUNNLAG_TYPE_YRKESSKADE_I_SOKNAD_IKKE_I_REGISTER),
    FRITAK_MELDEPLIKT(FAKTAGRUNNLAG_TYPE_FRITAK_MELDEPLIKT),
    INNVILGET_UFORETRYGD(FAKTAGRUNNLAG_TYPE_INNVILGET_UFORETRYGD),
    TIDSPUNKT_VURDERING(FAKTAGRUNNLAG_TYPE_TIDSPUNKT_VURDERING),
    GRUNNLAG_ANDRE_YTELSER(FAKTAGRUNNLAG_TYPE_GRUNNLAG_ANDRE_YTELSER),
    DODSFALL(FAKTAGRUNNLAG_TYPE_DODSFALL),
    AVSLAG_AARSAK(FAKTAGRUNNLAG_AVSLAG_AARSAK),
    NAV_KONTOR_KLAGE_VURDERING(FAKTAGRUNNLAG_TYPE_NAV_KONTOR_KLAGE_VURDERING),
    NAY_KLAGE_VURDERING(FAKTAGRUNNLAG_TYPE_NAY_KLAGE_VURDERING),
    KLAGE(FAKTAGRUNNLAG_TYPE_KLAGE),
    FLERE_PERIODER_MED_11_6_OG_11_18(FAKTAGRUNNLAG_TYPE_FLERE_PERIODER_MED_11_6_OG_11_18),
    HAR_PERIODE_MED_11_6(FAKTAGRUNNLAG_TYPE_HAR_PERIODE_MED_11_6),
    HAR_PERIODE_MED_11_18(FAKTAGRUNNLAG_TYPE_HAR_PERIODE_MED_11_18),
    FORSTEGANGSBEHANDLING(FAKTAGRUNNLAG_TYPE_FORSTEGANGSBEHANDLING),
    SOKNAD_UTENLANDSOPPHOLD(FAKTAGRUNNLAG_TYPE_SOKNAD_UTENLANDSOPPHOLD),
}

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type", visible = true)
public sealed class Faktagrunnlag(public val type: FaktagrunnlagType) {
    /** Angir om brukeren har flere AAP-perioder som samlet omfatter både § 11-6 og § 11-18. */
    @JsonTypeName(FAKTAGRUNNLAG_TYPE_FLERE_PERIODER_MED_11_6_OG_11_18)
    public data class FlerePerioderMed11_6Og11_18(
        val verdi: Boolean,
    ) : Faktagrunnlag(FaktagrunnlagType.FLERE_PERIODER_MED_11_6_OG_11_18)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_AAP_FOM_DATO)
    public data class AapFomDato(
        val dato: LocalDate
    ) : Faktagrunnlag(FaktagrunnlagType.AAP_FOM_DATO)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_KRAVDATO_UFORETRYGD)
    public data class KravdatoUføretrygd(
        val dato: LocalDate
    ) : Faktagrunnlag(FaktagrunnlagType.KRAVDATO_UFORETRYGD)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_SISTE_DAG_MED_YTELSE)
    public data class SisteDagMedYtelse(
        val dato: LocalDate
    ) : Faktagrunnlag(FaktagrunnlagType.SISTE_DAG_MED_YTELSE)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_DATO_AVKLART_FOR_JOBBSOK)
    public data class DatoAvklartForJobbsøk(
        val dato: LocalDate
    ) : Faktagrunnlag(FaktagrunnlagType.DATO_AVKLART_FOR_JOBBSOK)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_UTVIDET_AAP_FOM_DATO)
    public data class UtvidetAapFomDato(
        val dato: LocalDate
    ) : Faktagrunnlag(FaktagrunnlagType.UTVIDET_AAP_FOM_DATO)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_FRIST_DATO_11_7)
    public data class FristDato11_7(
        val frist: LocalDate
    ) : Faktagrunnlag(FaktagrunnlagType.FRIST_DATO_11_7)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_TILKJENT_YTELSE)
    public data class TilkjentYtelse(
        val dagsats: BigDecimal?,
        val gradertDagsats: BigDecimal?,
        val barnetilleggSats: BigDecimal?,
        val gradertBarnetillegg: BigDecimal?,
        val gradertDagsatsInkludertBarnetillegg: BigDecimal?,
        val barnetillegg: BigDecimal?,
        val antallBarn: Int?,
        val minsteÅrligYtelse: BigDecimal?,
        val minsteÅrligYtelseUnder25: BigDecimal?,
        val årligYtelse: BigDecimal?,
    ) : Faktagrunnlag(FaktagrunnlagType.TILKJENT_YTELSE)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_GRUNNLAG_BEREGNING)
    public data class GrunnlagBeregning(
        val beregningstidspunkt: LocalDate?,
        val beregningsgrunnlag: BigDecimal?,
        val inntekterPerÅr: List<InntektPerÅr>,
        val beregningsutfallKategori: BeregningsutfallKategori? = null,
    ) : Faktagrunnlag(FaktagrunnlagType.GRUNNLAG_BEREGNING) {
        public data class InntektPerÅr(val år: Year, val inntekt: BigDecimal)

        public enum class BeregningsutfallKategori {
            SISTE_AAR,
            GJENNOMSNITT,
            MINSTESATS_OVER_25,
            MINSTESATS_UNDER_25,
            INNTEKT_OVER_6G,
        }
    }

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_SYKDOMSVURDERING)
    public data class Sykdomsvurdering(
        val begrunnelse: String,
    ) : Faktagrunnlag(FaktagrunnlagType.SYKDOMSVURDERING)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_FORHOLD_TIL_ANDRE_YTELSER)
    public data class ForholdTilAndreYtelser(
        val fradragAndreYtelser: List<FradragYtelse>,
        val reduksjonArbeidsgiver: List<ReduksjonArbeidsgiver>,
        val refusjonskravTjenestepensjon: RefusjonskravTjenestepensjon?,
        val refusjonskravNavkontor: RefusjonskravNavkontor?,
        val samordningAndreYtelser: List<SamordningYtelse>,
        val samordningBarnepensjon: List<SamordningBarnepensjon>,
        val samordningUføre: List<SamordningUføre>,
        val sykestipend: List<Sykestipend>,
    ) : Faktagrunnlag(FaktagrunnlagType.FORHOLD_TIL_ANDRE_YTELSER) {

        public data class SamordningYtelse(
            val ytelseNavn: String,
            val gradering: Int,
            val fraOgMed: LocalDate,
            val tilOgMed: LocalDate,
        )

        public data class SamordningUføre(
            val virkningstidspunkt: LocalDate,
            val uføregradProsent: Int,
        )

        public data class ReduksjonArbeidsgiver(
            val fraOgMed: LocalDate,
            val tilOgMed: LocalDate,
        )

        public data class RefusjonskravTjenestepensjon(
            val skalEtterbetalingHoldesIgjen: Boolean,
            val fraOgMed: LocalDate?,
            val tilOgMed: LocalDate?,
        )

        public data class RefusjonskravNavkontor(
            val fraOgMed: LocalDate?,
            val tilOgMed: LocalDate?,
        )

        public data class Sykestipend(
            val fraOgMed: LocalDate,
            val tilOgMed: LocalDate,
        )

        public data class SamordningBarnepensjon(
            val fraOgMed: LocalDate,
            val tilOgMed: LocalDate?,
            val månedsats: BigDecimal,
        )

        public data class FradragYtelse(
            val ytelseNavn: String,
            val fraOgMed: LocalDate,
            val tilOgMed: LocalDate,
        )
    }


    @JsonTypeName(FAKTAGRUNNLAG_TYPE_FRITAK_MELDEPLIKT)
    public data class FritakMeldepliktGrunnlag(
        val fritakMeldepliktGrunnlag: List<FritakMeldepliktVurdering>
    ) : Faktagrunnlag(FaktagrunnlagType.FRITAK_MELDEPLIKT) {
        public data class FritakMeldepliktVurdering(
            val harFritak: Boolean,
            val fraDato: LocalDate,
            val tilDato: LocalDate?,
        )
    }

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_YRKESSKADE_BEREGNING)
    public data class YrkesskadeBeregning(
        val yrkesskader: List<Yrkesskade>,
        val andelAvNedsettelseSomSkyldesYrkesskade: Int?,
    ) : Faktagrunnlag(FaktagrunnlagType.YRKESSKADE_BEREGNING) {
        public data class Yrkesskade(
            val yrkesskadedato: LocalDate?,
            val arbeidsinntektPaaSkadetidspunktet: BigDecimal?,
            val relevantForArbeidsevne: Boolean,
            val diagnose: String?,
        )
    }

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_BARN_UTEN_BARNETILLEGG)
    public data class BarnUtenBarnetillegg(
        val barn: List<Barn>
    ) : Faktagrunnlag(FaktagrunnlagType.BARN_UTEN_BARNETILLEGG) {
        public data class Barn(
            val harForeldreAnsvar: Boolean,
            val begrunnelse: String,
            val erFosterforelder: Boolean? = null,
        )
    }

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_YRKESSKADE_I_SOKNAD_IKKE_I_REGISTER)
    public data class YrkesskadeISøknadIkkeIRegister(
        val verdi: Boolean,
    ) : Faktagrunnlag(FaktagrunnlagType.YRKESSKADE_I_SOKNAD_IKKE_I_REGISTER)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_INNVILGET_UFORETRYGD)
    public data class InnvilgetUføretrygd(
        val virkningsTidspunkt: LocalDate,
    ) : Faktagrunnlag(FaktagrunnlagType.INNVILGET_UFORETRYGD)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_TIDSPUNKT_VURDERING)
    public data class AarsakTidspunktVurdering(
        val aarsakBeregningsTidspunktVurdering: AarsakBeregningstidspunkt? = null,
        val aarsakYtterligereNedsattTidspunktVurdering: AarsakYtterligereNedsatt? = null,
    ) : Faktagrunnlag(FaktagrunnlagType.TIDSPUNKT_VURDERING) {

        public enum class AarsakBeregningstidspunkt {
            SYKEMELDINGSDATO,
            KRAVDATO,
            UFOERETIDSPUNKT,
            DATO_PAA_LEGEERKLAERING,
            HENVIST_TIL_BEHANDLING,
            SEKSTEN_AAR_SOM_BEREGNINGSTIDSPUNKT,
            ANNET,
        }

        public enum class AarsakYtterligereNedsatt {
            UFOERETIDSPUNKT,
            YTTERLIGERE_NEDSATT,
            OKT_UFOEREGRAD,
            IKKE_BETYDNING_IKKE_RELEVANT,
            ANNET,
        }
    }

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_DODSFALL)
    public data class Dødsfall(
        val dødsdato: LocalDate,
        val navn: String
    ) : Faktagrunnlag(FaktagrunnlagType.DODSFALL)

    @JsonTypeName(FAKTAGRUNNLAG_AVSLAG_AARSAK)
    public data class AvslagAarsak(
        val aarsak: AvslagsHjemmel
    ) : Faktagrunnlag(FaktagrunnlagType.AVSLAG_AARSAK)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_GRUNNLAG_ANDRE_YTELSER)
    public data class GrunnlagAndreYtelser(
        val sykepengeGrunnlagOver2G: Boolean,
        val ytelseType: String,
        val ytelseTom: LocalDate
    ) : Faktagrunnlag(FaktagrunnlagType.GRUNNLAG_ANDRE_YTELSER)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_NAV_KONTOR_KLAGE_VURDERING)
    public data class NavKontorKlagevurdering(
        val begrunnelse: String,
    ) : Faktagrunnlag(FaktagrunnlagType.NAV_KONTOR_KLAGE_VURDERING)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_NAY_KLAGE_VURDERING)
    public data class NayKlagevurdering(
        val begrunnelse: String,
    ) : Faktagrunnlag(FaktagrunnlagType.NAY_KLAGE_VURDERING)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_KLAGE)
    public data class Klage(
        val påklagetVedtaksdato: LocalDate?,
        val klagedato: LocalDate,
        val nayVurdering: String? = null,
        val navKontorVurdering: String? = null,
    ) : Faktagrunnlag(FaktagrunnlagType.KLAGE)

    /** Angir om brukeren har minst én AAP-periode etter § 11-6. */
    @JsonTypeName(FAKTAGRUNNLAG_TYPE_HAR_PERIODE_MED_11_6)
    public data class HarPeriodeMed11_6(
        val verdi: Boolean,
    ) : Faktagrunnlag(FaktagrunnlagType.HAR_PERIODE_MED_11_6)

    /** Angir om brukeren har minst én AAP-periode etter § 11-18. */
    @JsonTypeName(FAKTAGRUNNLAG_TYPE_HAR_PERIODE_MED_11_18)
    public data class HarPeriodeMed11_18(
        val verdi: Boolean,
    ) : Faktagrunnlag(FaktagrunnlagType.HAR_PERIODE_MED_11_18)

    /** Angir om vedtaket gjelder en førstegangsbehandling. Settes av behandlingsflyt. */
    @JsonTypeName(FAKTAGRUNNLAG_TYPE_FORSTEGANGSBEHANDLING)
    public data class Førstegangsbehandling(
        val verdi: Boolean,
    ) : Faktagrunnlag(FaktagrunnlagType.FORSTEGANGSBEHANDLING)

    @JsonTypeName(FAKTAGRUNNLAG_TYPE_SOKNAD_UTENLANDSOPPHOLD)
    public data class SøknadUtenlandsopphold(
        val søknadsdato: LocalDate,
        val fraOgMed: LocalDate,
        val tilOgMed: LocalDate,
        val land: String,
    ) : Faktagrunnlag(FaktagrunnlagType.SOKNAD_UTENLANDSOPPHOLD)

    public enum class AvslagsHjemmel {
        AVSLAG_11_2,
        AVSLAG_11_3,
        AVSLAG_11_4,
    }
}
