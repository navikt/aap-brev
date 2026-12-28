package no.nav.aap.brev.kontrakt

import no.nav.aap.komponenter.json.DefaultJsonMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FaktagrunnlagTest {
    @Test
    fun `søknad om utenlandsopphold kan sendes som faktagrunnlag`() {
        val json = """
            {
                "type": "SOKNAD_UTENLANDSOPPHOLD",
                "søknadsdato": "2026-03-03",
                "fraOgMed": "2026-04-04",
                "tilOgMed": "2026-05-05",
                "land": "Armenia"
            }
        """.trimIndent()
        val faktagrunnlag = DefaultJsonMapper.fromJson<Faktagrunnlag>(json)
        val mapper = DefaultJsonMapper.objectMapper()

        assertThat(faktagrunnlag).isEqualTo(
            Faktagrunnlag.SøknadUtenlandsopphold(
                søknadsdato = LocalDate.of(2026, 3, 3),
                fraOgMed = LocalDate.of(2026, 4, 4),
                tilOgMed = LocalDate.of(2026, 5, 5),
                land = "Armenia",
            )
        )
        assertThat(mapper.readTree(mapper.writeValueAsString(faktagrunnlag))).isEqualTo(mapper.readTree(json))
    }

    @Test
    fun `førstegangsbehandling kan sendes som faktagrunnlag`() {
        val json = """{"type":"FORSTEGANGSBEHANDLING","verdi":true}"""
        val faktagrunnlag = DefaultJsonMapper.fromJson<Faktagrunnlag>(json)
        val mapper = DefaultJsonMapper.objectMapper()

        assertThat(faktagrunnlag).isEqualTo(Faktagrunnlag.Førstegangsbehandling(true))
        assertThat(mapper.readTree(mapper.writeValueAsString(faktagrunnlag))).isEqualTo(mapper.readTree(json))
    }
}
