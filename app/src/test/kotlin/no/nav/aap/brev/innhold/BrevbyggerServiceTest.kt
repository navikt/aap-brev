package no.nav.aap.brev.innhold

import no.nav.aap.brev.IntegrationTest
import no.nav.aap.brev.bestilling.BrevbestillingId
import no.nav.aap.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.brev.bestilling.BrevbestillingRepositoryImpl
import no.nav.aap.brev.bestilling.Brevdata
import no.nav.aap.brev.bestilling.BrevmalJson
import no.nav.aap.brev.feil.ValideringsfeilException
import no.nav.aap.brev.bestilling.Brevmal
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.FAKTAGRUNNLAG_TYPE_AAP_FOM_DATO
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import no.nav.aap.brev.test.BrevmalBuilder
import no.nav.aap.brev.test.FileUtils
import no.nav.aap.brev.util.TimeUtils.formaterFullLengde
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.json.DefaultJsonMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Year

class BrevbyggerServiceTest : IntegrationTest() {

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = [true, false])
    fun `velger tekst for flere perioder med 11-6 og 11-18 bare når flagget er sant`(verdi: Boolean?) {
        val bestilling = opprettBrevbestilling(
            brukV3 = true,
            ferdigstillAutomatisk = false,
            brevtype = Brevtype.VEDTAK_11_18
        ).brevbestilling
        lateinit var forventetValg: Brevmal.TeksteditorElement.Valg
        lateinit var forventetBetingetTekst: Brevmal.TeksteditorElement.BetingetTekst

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            delmal {
                obligatorisk = true
                forventetValg = valg {
                    alternativ(kategori = KjentKategori.HAR_FLERE_PERIODER_MED_11_6_OG_11_18.name)
                }
                forventetBetingetTekst = betingetTekst(
                    listOf(KjentKategori.HAR_FLERE_PERIODER_MED_11_6_OG_11_18.name)
                )
            }
        })

        val faktagrunnlag = verdi?.let { setOf(Faktagrunnlag.FlerePerioderMed11_6Og11_18(it)) } ?: emptySet()
        lagreInitiellBrevdata(bestilling.referanse, faktagrunnlag)

        val brevdata = requireNotNull(hentBestilling(bestilling.referanse).brevdata)
        if (verdi == true) {
            assertThat(brevdata.valg).containsExactly(
                Brevdata.Valg(forventetValg.valg._id, forventetValg.valg.alternativer.single()._key)
            )
            assertThat(brevdata.betingetTekst)
                .containsExactly(Brevdata.BetingetTekst(forventetBetingetTekst.tekst._id))
        } else {
            assertThat(brevdata.valg).isEmpty()
            assertThat(brevdata.betingetTekst).isEmpty()
        }
        assertThat(brevdata.automatiskValgteValg).isEqualTo(brevdata.valg)
        assertThat(brevdata.faktagrunnlag).isEmpty()
    }

    @Test
    fun `lagrer initielle brevdata`() {
        val brevmal = FileUtils.lesFilTilJson<BrevmalJson>("brevmal.json")
        val aapFomDato = Faktagrunnlag.AapFomDato(LocalDate.now())
        val faktagrunnlag = setOf(aapFomDato)

        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling
        oppdaterBrevmalJson(bestilling.id, brevmal)
        lagreInitiellBrevdata(bestilling.referanse, faktagrunnlag)

        val oppdatertBestilling = hentBestilling(bestilling.referanse)

        assertThat(oppdatertBestilling.brevdata?.delmaler)
            .containsExactlyInAnyOrder(
                Brevdata.Delmal(
                    id = "49d9c7a7-29db-43c6-aece-45e97314a50a",
                )
            )
        assertThat(oppdatertBestilling.brevdata?.automatiskValgteDelmalIder)
            .containsExactly("49d9c7a7-29db-43c6-aece-45e97314a50a")

        assertThat(oppdatertBestilling.brevdata?.faktagrunnlag).containsExactlyInAnyOrder(
            Brevdata.Faktagrunnlag(
                FAKTAGRUNNLAG_TYPE_AAP_FOM_DATO,
                aapFomDato.dato.formaterFullLengde(bestilling.språk)
            )
        )
    }

    @Test
    fun `lagrer initielle valg og betinget tekst basert pa kategorier`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        lateinit var forventetValg: Brevmal.TeksteditorElement.Valg
        lateinit var forventetBetingetTekst: Brevmal.TeksteditorElement.BetingetTekst

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            delmal {
                forventetValg = valg {
                    alternativ(kategori = null)
                    alternativ(kategori = "UKJENT_KATEGORI")
                    alternativ(kategori = KjentKategori.HAR_BARNETILLEGG.name)
                }
                valg {
                    alternativ(kategori = null)
                    alternativ(kategori = "UKJENT_KATEGORI")
                }
                forventetBetingetTekst = betingetTekst(
                    listOf(KjentKategori.HAR_BARNETILLEGG.name),
                    emptyList()
                )
                betingetTekst(
                    listOf("UKJENT_KATEGORI"),
                    emptyList()
                )
            }
        })

        lagreInitiellBrevdata(
            bestilling.referanse,
            setOf(
                Faktagrunnlag.TilkjentYtelse(
                    dagsats = null,
                    gradertDagsats = null,
                    barnetilleggSats = null,
                    gradertBarnetillegg = null,
                    gradertDagsatsInkludertBarnetillegg = null,
                    barnetillegg = BigDecimal("76"),
                    antallBarn = 2,
                    minsteÅrligYtelse = null,
                    minsteÅrligYtelseUnder25 = null,
                    årligYtelse = null
                )
            )
        )

        val oppdatertBestilling = hentBestilling(bestilling.referanse)

        assertThat(oppdatertBestilling.brevdata?.valg).containsExactly(
            Brevdata.Valg(
                id = forventetValg.valg._id,
                key = forventetValg.valg.alternativer[2]._key,
            )
        )
        assertThat(oppdatertBestilling.brevdata?.automatiskValgteValg)
            .isEqualTo(oppdatertBestilling.brevdata?.valg)
        assertThat(oppdatertBestilling.brevdata?.betingetTekst).containsExactly(
            Brevdata.BetingetTekst(forventetBetingetTekst.tekst._id)
        )
    }

    @Test
    fun `lagrer ikke initielle valg og betinget tekst når det ikke utledes noen kategorier basert på faktagrunnlag`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            delmal {
                valg {
                    alternativ(KjentKategori.HAR_BARNETILLEGG.name)
                }
                betingetTekst(
                    listOf(KjentKategori.HAR_BARNETILLEGG.name),
                )
            }
        })

        lagreInitiellBrevdata(
            bestilling.referanse,
            setOf(
                Faktagrunnlag.TilkjentYtelse(
                    dagsats = null,
                    gradertDagsats = null,
                    barnetilleggSats = null,
                    gradertBarnetillegg = null,
                    gradertDagsatsInkludertBarnetillegg = null,
                    barnetillegg = BigDecimal.ZERO,
                    antallBarn = 0,
                    minsteÅrligYtelse = null,
                    minsteÅrligYtelseUnder25 = null,
                    årligYtelse = null
                )
            )
        )

        val oppdatertBestilling = hentBestilling(bestilling.referanse)

        assertThat(oppdatertBestilling.brevdata?.valg).isEmpty()
        assertThat(oppdatertBestilling.brevdata?.betingetTekst).isEmpty()
    }

    @Test
    fun `validerFerdigstilling er ok dersom brevet kan sendes`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        lagreInitiellBrevdata(
            bestilling.referanse, setOf(
                Faktagrunnlag.AapFomDato(LocalDate.now()),
                Faktagrunnlag.GrunnlagBeregning(
                    beregningstidspunkt = LocalDate.now(),
                    beregningsgrunnlag = BigDecimal("123123"),
                    inntekterPerÅr = listOf(
                        Faktagrunnlag.GrunnlagBeregning.InntektPerÅr(
                            Year.of(2022),
                            BigDecimal("321321")
                        )
                    )
                ),
                Faktagrunnlag.Sykdomsvurdering("Begrunnelse")
            )
        )
        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = false
            delmal {
                obligatorisk = false
            }
            delmal {

                obligatorisk = true
                faktagrunnlag(KjentFaktagrunnlag.AAP_FOM_DATO.name)
                val valg1 = valg {
                    obligatorisk = true
                    alternativ("kategori_1", listOf(KjentFaktagrunnlag.BEREGNINGSTIDSPUNKT.name))
                    alternativ("kategori_2", emptyList())
                }

                val betingetTekst1 = betingetTekst(
                    listOf("kategori_1"), listOf(KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_1_AARSTALL.name)
                )
                val fritekst = fritekst()

                oppdaterBrevdata(bestilling.referanse) {
                    this.copy(
                        delmaler = listOf(Brevdata.Delmal(_id)),
                        faktagrunnlag = listOf(
                            Brevdata.Faktagrunnlag(KjentFaktagrunnlag.AAP_FOM_DATO.name, "AAP_FOM_DATO"),
                            Brevdata.Faktagrunnlag(KjentFaktagrunnlag.BEREGNINGSTIDSPUNKT.name, "BEREGNINGSTIDSPUNKT"),
                            Brevdata.Faktagrunnlag(KjentFaktagrunnlag.BEREGNINGSGRUNNLAG.name, "BEREGNINGSGRUNNLAG"),
                            Brevdata.Faktagrunnlag(
                                KjentFaktagrunnlag.GRUNNLAG_BEREGNING_AAR_1_AARSTALL.name,
                                "GRUNNLAG_BEREGNING_AAR_1_AARSTALL"
                            ),
                            Brevdata.Faktagrunnlag(
                                KjentFaktagrunnlag.SYKDOMSVURDERING.name,
                                "SYKDOMSVURDERING",
                            )
                        ),
                        valg = listOf(Brevdata.Valg(valg1.valg._id, valg1.valg.alternativer.first()._key)),
                        betingetTekst = listOf(
                            Brevdata.BetingetTekst(betingetTekst1.tekst._id)
                        ),
                        fritekster = listOf(
                            Brevdata.Fritekst(
                                _id,
                                fritekst._key,
                                Brevdata.FritekstJson(DefaultJsonMapper.fromJson("""{"fritekst": "abc"}"""))
                            )
                        )
                    )
                }
            }

        })
        assertDoesNotThrow {
            validerFerdigstilling(bestilling.referanse)
        }
    }

    @Test
    fun `validerFerdigstilling feiler dersom obligatorisk delmal ikke er valgt`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        lateinit var manglendeDelmal: Brevmal.DelmalValg
        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = false
            val delmal1 = delmal {
                obligatorisk = false
            }
            manglendeDelmal = delmal {
                obligatorisk = true
            }
            oppdaterBrevdata(bestilling.referanse) {
                this.copy(delmaler = listOf(Brevdata.Delmal(delmal1.delmal._id)))
            }
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke ferdigstille brevbestilling med referanse=${bestilling.referanse.referanse}. Validering av brevinnhold feilet: Mangler obligatoriske delmaler med id ${manglendeDelmal.delmal._id}."
        )
    }

    @Test
    fun `validerFerdigstilling feiler dersom fritekst i valgt delmal mangler`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        lateinit var delmalMedMangler: Brevmal.DelmalValg
        lateinit var manglendeFritekst: Brevmal.TeksteditorElement.Fritekst
        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = false
            delmalMedMangler = delmal {
                manglendeFritekst = fritekst()
            }
            oppdaterBrevdata(bestilling.referanse) {
                this.copy(delmaler = listOf(Brevdata.Delmal(delmalMedMangler.delmal._id)))
            }
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke ferdigstille brevbestilling med referanse=${bestilling.referanse.referanse}. Validering av brevinnhold feilet: Mangler fritekst(er) med key ${manglendeFritekst._key} for delmal med id ${delmalMedMangler.delmal?._id}."
        )
    }

    @Test
    fun `validerFerdigstilling feiler dersom faktagrunnlag mangler verdi`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = false
            delmal {
                faktagrunnlag(KjentFaktagrunnlag.AAP_FOM_DATO.name)
                val valg1 = valg {
                    obligatorisk = true
                    alternativ("kategori_1", listOf(KjentFaktagrunnlag.BEREGNINGSGRUNNLAG.name))
                    alternativ("kategori_2", listOf(KjentFaktagrunnlag.DAGSATS.name))
                }
                val betingetTekst1 =
                    betingetTekst(listOf("kategori_1", "kategori_2"), listOf(KjentFaktagrunnlag.BARNETILLEGG_SATS.name))
                oppdaterBrevdata(bestilling.referanse) {
                    this.copy(
                        delmaler = listOf(Brevdata.Delmal(_id)),
                        valg = listOf(
                            Brevdata.Valg(
                                valg1.valg._id,
                                valg1.valg.alternativer.first()._key,
                            )
                        ),
                        betingetTekst = listOf(Brevdata.BetingetTekst(betingetTekst1.tekst._id))
                    )
                }
            }
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke ferdigstille brevbestilling med referanse=${bestilling.referanse.referanse}. Validering av brevinnhold feilet: Mangler faktagrunnlag for ${KjentFaktagrunnlag.AAP_FOM_DATO.name},${KjentFaktagrunnlag.BEREGNINGSGRUNNLAG.name},${KjentFaktagrunnlag.BARNETILLEGG_SATS.name}."
        )
    }

    @Test
    fun `validerFerdigstilling feiler dersom obligatorisk valg ikke er valgt`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        lateinit var delmalMedMangler: Brevmal.DelmalValg
        lateinit var manglendeValg: Brevmal.TeksteditorElement.Valg
        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = false
            delmalMedMangler = delmal {
                manglendeValg = valg {
                    obligatorisk = true
                    alternativ("kategori_1", emptyList())
                    alternativ("kategori_2", emptyList())
                }
            }
            oppdaterBrevdata(bestilling.referanse) {
                this.copy(delmaler = listOf(Brevdata.Delmal(delmalMedMangler.delmal._id)))
            }
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke ferdigstille brevbestilling med referanse=${bestilling.referanse.referanse}. Validering av brevinnhold feilet: Obligatorisk(e) valg med id ${manglendeValg?.valg?._id} er ikke valgt."
        )
    }

    @Test
    fun `validerFerdigstilling feiler dersom valgt valg mangler faktagrunnlag`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = false
            delmal {
                val valg1 = valg {
                    obligatorisk = true
                    alternativ("kategori_1", emptyList())
                    alternativ("kategori_1", listOf(KjentFaktagrunnlag.BEREGNINGSTIDSPUNKT.name))
                }

                oppdaterBrevdata(bestilling.referanse) {
                    this.copy(
                        delmaler = listOf(Brevdata.Delmal(_id)),
                        valg = listOf(
                            Brevdata.Valg(
                                valg1.valg._id,
                                valg1.valg.alternativer[1]._key,
                            )
                        )
                    )
                }
            }
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke ferdigstille brevbestilling med referanse=${bestilling.referanse.referanse}. Validering av brevinnhold feilet: Mangler faktagrunnlag for ${KjentFaktagrunnlag.BEREGNINGSTIDSPUNKT.name}."
        )
    }

    @Test
    fun `validerAutomatiskFerdigstilling er ok dersom brevet kan sendes automatisk`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling
        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = true
            delmal {
                obligatorisk = true
                faktagrunnlag(KjentFaktagrunnlag.AAP_FOM_DATO.name)
            }
        })
        lagreInitiellBrevdata(bestilling.referanse, setOf(Faktagrunnlag.AapFomDato(LocalDate.now())))
        assertDoesNotThrow {
            validerAutomatiskFerdigstilling(bestilling.referanse)
        }
    }

    @Test
    fun `validerAutomatiskFerdigstilling feiler dersom brevet ikke kan sendes automatisk`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = false
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerAutomatiskFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke automatisk ferdigstille brevbestilling: Brevmal er ikke konfigurert til at brevet kan sendes automatisk."
        )
    }

    @Test
    fun `validerAutomatiskFerdigstilling feiler ikke dersom brevet har delmaler som ikke er obligatorisk`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = true
            delmal { obligatorisk = false }
        })
        assertDoesNotThrow {
            validerAutomatiskFerdigstilling(bestilling.referanse)
        }
    }

    @Test
    fun `validerAutomatiskFerdigstilling feiler dersom brevmal har faktagrunnlag uten verdi`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = true
            delmal {
                obligatorisk = true
                faktagrunnlag(KjentFaktagrunnlag.AAP_FOM_DATO.name)
                faktagrunnlag(KjentFaktagrunnlag.DAGSATS.name)
            }
        })
        lagreInitiellBrevdata(bestilling.referanse, setOf(Faktagrunnlag.AapFomDato(LocalDate.now())))
        val exception = assertThrows<ValideringsfeilException> {
            validerAutomatiskFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke automatisk ferdigstille brevbestilling: Mangler faktagrunnlag for ${KjentFaktagrunnlag.DAGSATS}."
        )
    }

    @Test
    fun `validerAutomatiskFerdigstilling feiler dersom brevmal inneholder valg`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = true
            delmal {
                obligatorisk = true
                valg {
                    obligatorisk = false
                    alternativ("kategori_1")
                    alternativ("kategori_2")
                    fritekst()
                }
            }
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerAutomatiskFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).contains(
            "Kan ikke automatisk ferdigstille brevbestilling: Mangler obligatoriske delmaler med id"
        )
    }

    @Test
    fun `validerAutomatiskFerdigstilling feiler dersom brevmal inneholder fritekst`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = true
            delmal {
                obligatorisk = true
                fritekst()
            }
        })
        val exception = assertThrows<ValideringsfeilException> {
            validerAutomatiskFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).contains(
            "Kan ikke automatisk ferdigstille brevbestilling: Mangler obligatoriske delmaler med id"
        )
    }

    @Test
    fun `validerAutomatiskFerdigstilling feiler dersom brevmal inneholder betinget tekst`() {
        val bestilling = opprettBrevbestilling(brukV3 = true, ferdigstillAutomatisk = false).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            kanSendesAutomatisk = true
            delmal {
                obligatorisk = true
                betingetTekst(listOf("kategori_1", "kategori_2"), listOf(KjentFaktagrunnlag.AAP_FOM_DATO.name))
            }
        })
        lagreInitiellBrevdata(bestilling.referanse, setOf(Faktagrunnlag.AapFomDato(LocalDate.now())))
        val exception = assertThrows<ValideringsfeilException> {
            validerAutomatiskFerdigstilling(bestilling.referanse)
        }
        assertThat(exception.message).isEqualTo(
            "Kan ikke automatisk ferdigstille brevbestilling: Det er delmaler som inneholder betinget tekst."
        )
    }

    private fun validerFerdigstilling(referanse: BrevbestillingReferanse) {
        dataSource.transaction { connection ->
            val brevbyggerService = BrevbyggerService.konstruer(connection)
            brevbyggerService.validerFerdigstilling(referanse)
        }
    }

    private fun validerAutomatiskFerdigstilling(referanse: BrevbestillingReferanse) {
        dataSource.transaction { connection ->
            val brevbyggerService = BrevbyggerService.konstruer(connection)
            brevbyggerService.validerAutomatiskFerdigstilling(referanse)
        }
    }

    private fun oppdaterBrevmal(id: BrevbestillingId, brevmal: Brevmal) {
        oppdaterBrevmalJson(id, DefaultJsonMapper.fromJson(DefaultJsonMapper.toJson(brevmal)))
    }

    private fun oppdaterBrevmalJson(id: BrevbestillingId, brevmalJson: BrevmalJson) {
        dataSource.transaction { connection ->
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)
            brevbestillingRepository.oppdaterBrevmal(id, brevmalJson)
        }
    }

    private fun lagreInitiellBrevdata(referanse: BrevbestillingReferanse, faktagrunnlag: Set<Faktagrunnlag>) {
        dataSource.transaction { connection ->
            val brevbyggerService = BrevbyggerService.konstruer(connection)
            brevbyggerService.lagreInitiellBrevdata(referanse, faktagrunnlag)
        }
    }

    private fun oppdaterBrevdata(referanse: BrevbestillingReferanse, oppdater: Brevdata.() -> Brevdata) {
        dataSource.transaction { connection ->
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)
            val bestilling = brevbestillingRepository.hent(referanse)
            val eksisterendeBrevdata = bestilling.brevdata ?: Brevdata(
                delmaler = emptyList(),
                faktagrunnlag = emptyList(),
                tabeller = emptyList(),
                valg = emptyList(),
                betingetTekst = emptyList(),
                fritekster = emptyList()
            )
            brevbestillingRepository.oppdaterBrevdata(bestilling.id, oppdater(eksisterendeBrevdata))
        }
    }

    @Test
    fun `lagreInitiellBrevdata velger arbeidsevne-delmalen automatisk ved INNVILGELSE`() {
        dataSource.transaction { connection ->
            val bestilling = opprettBrevbestilling(
                brukV3 = true,
                ferdigstillAutomatisk = false,
                brevtype = Brevtype.INNVILGELSE
            ).brevbestilling
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)
            oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
                delmal { obligatorisk = true }
                delmal {
                    obligatorisk = false
                    _id = DelmalSpesifikasjon.ARBEIDSEVNE_OG_BEHOV.id
                }
            })

            lagreInitiellBrevdata(bestilling.referanse, emptySet())

            val oppdatertBestilling = brevbestillingRepository.hent(bestilling.referanse)
            assertThat(oppdatertBestilling.brevdata?.delmaler).hasSize(2)
            assertThat(oppdatertBestilling.brevdata?.delmaler?.map { it.id })
                .contains(DelmalSpesifikasjon.ARBEIDSEVNE_OG_BEHOV.id)
        }
    }

    @Test
    fun `lagreInitiellBrevdata velger fritak-delmalen automatisk ved INNVILGELSE når det er fritak`() {
        dataSource.transaction { connection ->
            val bestilling = opprettBrevbestilling(
                brukV3 = true,
                ferdigstillAutomatisk = false,
                brevtype = Brevtype.INNVILGELSE
            ).brevbestilling
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)
            oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
                delmal { obligatorisk = true }
                delmal {
                    obligatorisk = false
                    _id = DelmalSpesifikasjon.FRITAK_MELDEPLIKT.id
                }
            })

            lagreInitiellBrevdata(
                bestilling.referanse, setOf(
                    Faktagrunnlag.FritakMeldepliktGrunnlag(
                        listOf(
                            Faktagrunnlag.FritakMeldepliktGrunnlag.FritakMeldepliktVurdering(
                                true,
                                LocalDate.now(), null
                            )
                        )
                    )
                )
            )

            val oppdatertBestilling = brevbestillingRepository.hent(bestilling.referanse)
            assertThat(oppdatertBestilling.brevdata?.delmaler).hasSize(2)
            assertThat(oppdatertBestilling.brevdata?.delmaler?.map { it.id })
                .contains(DelmalSpesifikasjon.FRITAK_MELDEPLIKT.id)
        }
    }

    @Test
    fun `lagreInitiellBrevdata velger IKKE arbeidsevne-delmalen ved AVSLAG`() {
        dataSource.transaction { connection ->
            val bestilling = opprettBrevbestilling(
                brukV3 = true,
                ferdigstillAutomatisk = false,
                brevtype = Brevtype.AVSLAG
            ).brevbestilling
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)

            oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
                delmal { obligatorisk = true }
                delmal {
                    obligatorisk = false
                    _id = DelmalSpesifikasjon.ARBEIDSEVNE_OG_BEHOV.id
                }
            })

            lagreInitiellBrevdata(bestilling.referanse, emptySet())

            val oppdatertBestilling = brevbestillingRepository.hent(bestilling.referanse)
            assertThat(oppdatertBestilling.brevdata?.delmaler).hasSize(1)  // Only obligatorisk
            assertThat(oppdatertBestilling.brevdata?.delmaler?.map { it.id })
                .doesNotContain(DelmalSpesifikasjon.ARBEIDSEVNE_OG_BEHOV.id)
        }
    }

    @Test
    fun `lagreInitiellBrevdata velger IKKE fritak-meldeplikt-delmalen ved AVSLAG`() {
        dataSource.transaction { connection ->
            val bestilling = opprettBrevbestilling(
                brukV3 = true,
                ferdigstillAutomatisk = false,
                brevtype = Brevtype.AVSLAG
            ).brevbestilling
            val brevbestillingRepository = BrevbestillingRepositoryImpl(connection)

            oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
                delmal { obligatorisk = true }
                delmal {
                    obligatorisk = false
                    _id = DelmalSpesifikasjon.FRITAK_MELDEPLIKT.id
                }
            })

            lagreInitiellBrevdata(bestilling.referanse, emptySet())

            val oppdatertBestilling = brevbestillingRepository.hent(bestilling.referanse)
            assertThat(oppdatertBestilling.brevdata?.delmaler).hasSize(1)  // Only obligatorisk
            assertThat(oppdatertBestilling.brevdata?.delmaler?.map { it.id })
                .doesNotContain(DelmalSpesifikasjon.FRITAK_MELDEPLIKT.id)
        }
    }

    @Test
    fun `velger hele perioden med AAP automatisk ved VEDTAK_11_18`() {
        val bestilling = opprettBrevbestilling(
            brukV3 = true,
            ferdigstillAutomatisk = false,
            brevtype = Brevtype.VEDTAK_11_18
        ).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            delmal {
                _id = DelmalSpesifikasjon.HELE_PERIODEN_MED_AAP.id
                obligatorisk = false
            }
            delmal {
                _id = DelmalSpesifikasjon.BEREGNING_1.id
                obligatorisk = false
            }
            delmal {
                _id = DelmalSpesifikasjon.BEREGNING_2.id
                obligatorisk = false
            }
        })

        lagreInitiellBrevdata(bestilling.referanse, emptySet())

        val brevdata = requireNotNull(hentBestilling(bestilling.referanse).brevdata)
        assertThat(brevdata.delmaler)
            .containsExactly(Brevdata.Delmal(DelmalSpesifikasjon.HELE_PERIODEN_MED_AAP.id))
        assertThat(brevdata.automatiskValgteDelmalIder)
            .containsExactly(DelmalSpesifikasjon.HELE_PERIODEN_MED_AAP.id)
    }

    @ParameterizedTest
    @CsvSource(
        "VEDTAK_11_18, true, true",
        "VEDTAK_11_18, true, false",
        "VEDTAK_11_18, false, true",
        "INNVILGELSE, true, true",
    )
    fun `velger tilgjengelige beregningsdelmaler bare ved førstegangsbehandling av VEDTAK_11_18`(
        brevtype: Brevtype,
        førstegangsbehandling: Boolean,
        harBeggeBeregningsdelmaler: Boolean,
    ) {
        val bestilling = opprettBrevbestilling(
            brukV3 = true,
            ferdigstillAutomatisk = false,
            brevtype = brevtype,
        ).brevbestilling
        val beregningsdelmaler = listOfNotNull(
            DelmalSpesifikasjon.BEREGNING_1.id,
            DelmalSpesifikasjon.BEREGNING_2.id.takeIf { harBeggeBeregningsdelmaler },
        )
        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            beregningsdelmaler.forEach { delmalId ->
                delmal {
                    _id = delmalId
                    obligatorisk = false
                }
            }
        })

        lagreInitiellBrevdata(bestilling.referanse, setOf(Faktagrunnlag.Førstegangsbehandling(førstegangsbehandling)))

        val forventedeDelmaler = if (brevtype == Brevtype.VEDTAK_11_18 && førstegangsbehandling) {
            beregningsdelmaler
        } else {
            emptyList()
        }
        val brevdata = requireNotNull(hentBestilling(bestilling.referanse).brevdata)
        assertThat(brevdata.delmaler.map { it.id }).containsExactlyInAnyOrderElementsOf(forventedeDelmaler)
        assertThat(brevdata.automatiskValgteDelmalIder).containsExactlyInAnyOrderElementsOf(forventedeDelmaler)
    }

    @ParameterizedTest
    @CsvSource(
        "VEDTAK_11_18, true, false",
        "VEDTAK_11_18, false, true",
        "VEDTAK_11_18, true, true",
        "VEDTAK_11_18, false, false",
        "INNVILGELSE, true, true",
    )
    fun `velger periodiserte delmaler bare ved VEDTAK_11_18`(
        brevtype: Brevtype,
        harPeriodeMed11_6: Boolean,
        harPeriodeMed11_18: Boolean,
    ) {
        val bestilling = opprettBrevbestilling(
            brukV3 = true,
            ferdigstillAutomatisk = false,
            brevtype = brevtype,
        ).brevbestilling
        val delmal11_6 = DelmalSpesifikasjon.PERIODISERT_11_6.id
        val delmal11_18 = DelmalSpesifikasjon.PERIODISERT_11_18.id
        val helePerioden = DelmalSpesifikasjon.HELE_PERIODEN_MED_AAP.id
        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            listOf(delmal11_6, delmal11_18, helePerioden).forEach { delmalId ->
                delmal {
                    _id = delmalId
                    obligatorisk = false
                }
            }
        })

        lagreInitiellBrevdata(
            bestilling.referanse,
            setOf(Faktagrunnlag.HarPeriodeMed11_6(harPeriodeMed11_6), Faktagrunnlag.HarPeriodeMed11_18(harPeriodeMed11_18)),
        )

        val forventedeDelmaler = if (brevtype == Brevtype.VEDTAK_11_18) {
            listOfNotNull(helePerioden, delmal11_6.takeIf { harPeriodeMed11_6 }, delmal11_18.takeIf { harPeriodeMed11_18 })
        } else {
            emptyList()
        }
        val brevdata = requireNotNull(hentBestilling(bestilling.referanse).brevdata)
        assertThat(brevdata.delmaler.map { it.id }).containsExactlyInAnyOrderElementsOf(forventedeDelmaler)
        assertThat(brevdata.automatiskValgteDelmalIder).containsExactlyInAnyOrderElementsOf(forventedeDelmaler)
    }


    @Test
    fun `velger refusjonsdelmal og sosialstønad ved refusjonskrav fra Nav-kontor`() {
        val bestilling = opprettBrevbestilling(
            brukV3 = true,
            ferdigstillAutomatisk = false,
            brevtype = Brevtype.INNVILGELSE
        ).brevbestilling

        lateinit var refusjonsvalg: Brevmal.TeksteditorElement.Valg

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            delmal {
                _id = DelmalSpesifikasjon.REFUSJONSKRAV.id
                obligatorisk = false
                refusjonsvalg = valg {
                    alternativ(kategori = null)
                    alternativ(kategori = KjentKategori.HAR_REFUSJONSKRAV_NAVKONTOR.name)
                }
            }
        })

        lagreInitiellBrevdata(
            bestilling.referanse,
            setOf(
                Faktagrunnlag.ForholdTilAndreYtelser(
                    fradragAndreYtelser = emptyList(),
                    reduksjonArbeidsgiver = emptyList(),
                    refusjonskravTjenestepensjon = null,
                    refusjonskravNavkontor =
                        Faktagrunnlag.ForholdTilAndreYtelser.RefusjonskravNavkontor(
                            fraOgMed = LocalDate.of(2026, 1, 1),
                            tilOgMed = LocalDate.of(2026, 1, 31)
                        ),
                    samordningAndreYtelser = emptyList(),
                    samordningBarnepensjon = emptyList(),
                    samordningUføre = emptyList(),
                    sykestipend = emptyList()
                )
            )
        )

        val brevdata = requireNotNull(hentBestilling(bestilling.referanse).brevdata)
        val forventetValg = Brevdata.Valg(
            id = refusjonsvalg.valg._id,
            key = refusjonsvalg.valg.alternativer[1]._key
        )

        assertThat(brevdata.delmaler)
            .containsExactly(Brevdata.Delmal(DelmalSpesifikasjon.REFUSJONSKRAV.id))
        assertThat(brevdata.automatiskValgteDelmalIder)
            .containsExactly(DelmalSpesifikasjon.REFUSJONSKRAV.id)
        assertThat(brevdata.valg).containsExactly(forventetValg)
        assertThat(brevdata.automatiskValgteValg).containsExactly(forventetValg)
    }

    @Test
    fun `velger ikke refusjonsdelmal uten refusjonskrav`() {
        val bestilling = opprettBrevbestilling(
            brukV3 = true,
            ferdigstillAutomatisk = false,
            brevtype = Brevtype.INNVILGELSE
        ).brevbestilling

        oppdaterBrevmal(bestilling.id, BrevmalBuilder.builder {
            delmal {
                _id = DelmalSpesifikasjon.REFUSJONSKRAV.id
                obligatorisk = false
                valg {
                    alternativ(kategori = KjentKategori.HAR_REFUSJONSKRAV_NAVKONTOR.name)
                }
            }
        })

        lagreInitiellBrevdata(bestilling.referanse, emptySet())

        val brevdata = requireNotNull(hentBestilling(bestilling.referanse).brevdata)

        assertThat(brevdata.delmaler).isEmpty()
        assertThat(brevdata.automatiskValgteDelmalIder).isEmpty()
        assertThat(brevdata.valg).isEmpty()
        assertThat(brevdata.automatiskValgteValg).isEmpty()
    }
}
