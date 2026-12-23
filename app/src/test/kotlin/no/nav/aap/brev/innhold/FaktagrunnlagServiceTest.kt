package no.nav.aap.brev.innhold

import io.mockk.mockk
import no.nav.aap.brev.bestilling.BrevbestillingRepository
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import no.nav.aap.brev.kontrakt.Språk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FaktagrunnlagServiceTest {

    private val service = FaktagrunnlagService(mockk<BrevbestillingRepository>(relaxed = true))

    @Test
    fun `søknad om utenlandsopphold gir søknadsdato, oppholdsdatoer og land til brevet`() {
        val faktagrunnlag = setOf(
            Faktagrunnlag.SøknadUtenlandsopphold(
                søknadsdato = LocalDate.of(2026, 3, 3),
                fraOgMed = LocalDate.of(2026, 4, 4),
                tilOgMed = LocalDate.of(2026, 5, 5),
                land = "Spania",
            )
        )

        val resultat = service.faktagrunnlagTilTekst(faktagrunnlag, Språk.NB)

        assertThat(resultat).isEqualTo(
            mapOf(
                KjentFaktagrunnlag.UTENLANDSOPPHOLD_SOKNADSDATO to "3. mars 2026",
                KjentFaktagrunnlag.UTENLANDSOPPHOLD_FOM to "4. april 2026",
                KjentFaktagrunnlag.UTENLANDSOPPHOLD_TOM to "5. mai 2026",
                KjentFaktagrunnlag.UTENLANDSOPPHOLD_LAND to "Spania",
            )
        )
    }

    @Test
    fun `YrkesskadeBeregning - andel av nedsettelsen formateres med prosenttegn`() {
        val faktagrunnlag = setOf(
            Faktagrunnlag.YrkesskadeBeregning(
                yrkesskader = emptyList(),
                andelAvNedsettelseSomSkyldesYrkesskade = 70,
            )
        )

        val resultat = service.faktagrunnlagTilTekst(faktagrunnlag, Språk.NB)

        assertThat(resultat[KjentFaktagrunnlag.YRKESSKADE_ANDEL_AV_NEDSETTELSEN]).isEqualTo("70")
    }

    @Test
    fun `YrkesskadeBeregning - null andel gir ingen innslag i map`() {
        val faktagrunnlag = setOf(
            Faktagrunnlag.YrkesskadeBeregning(
                yrkesskader = emptyList(),
                andelAvNedsettelseSomSkyldesYrkesskade = null,
            )
        )

        val resultat = service.faktagrunnlagTilTekst(faktagrunnlag, Språk.NB)

        assertThat(resultat).doesNotContainKey(KjentFaktagrunnlag.YRKESSKADE_ANDEL_AV_NEDSETTELSEN)
    }
}
