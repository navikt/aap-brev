package no.nav.aap.brev.kontrakt

import no.nav.aap.komponenter.json.DefaultJsonMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class FaktagrunnlagTest {
    @Test
    fun `førstegangsbehandling kan sendes som faktagrunnlag`() {
        val json = """{"type":"FORSTEGANGSBEHANDLING","verdi":true}"""
        val faktagrunnlag = DefaultJsonMapper.fromJson<Faktagrunnlag>(json)
        val mapper = DefaultJsonMapper.objectMapper()

        assertThat(faktagrunnlag).isEqualTo(Faktagrunnlag.Førstegangsbehandling(true))
        assertThat(mapper.readTree(mapper.writeValueAsString(faktagrunnlag))).isEqualTo(mapper.readTree(json))
    }
}
