package no.nav.familie.ef.sak.utestengelse

import no.nav.familie.ef.sak.OppslagSpringRunnerTest
import no.nav.familie.ef.sak.fagsak.domain.PersonIdent
import no.nav.familie.ef.sak.infrastruktur.config.RolleConfig
import no.nav.familie.ef.sak.repository.fagsakPerson
import no.nav.familie.ef.sak.repository.findByIdOrThrow
import no.nav.familie.kontrakter.felles.Månedsperiode
import no.nav.familie.kontrakter.felles.Ressurs
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.exchange
import org.springframework.http.HttpEntity
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.time.YearMonth
import java.util.UUID

internal class UtestengelseControllerTest : OppslagSpringRunnerTest() {
    @Autowired
    private lateinit var utestengelseRepository: UtestengelseRepository

    @Autowired
    private lateinit var rolleConfig: RolleConfig

    private val fagsakPerson = fagsakPerson()
    private val fagsakPersonUtenTilgang = fagsakPerson(identer = setOf(PersonIdent("ikkeTilgang")))

    private val periode = Månedsperiode(YearMonth.of(2022, 1), YearMonth.of(2022, 3))
    private val nyPeriode = Månedsperiode(YearMonth.of(2023, 1), YearMonth.of(2023, 3))

    private val saksbehandlerToken: String
        get() = onBehalfOfToken(role = rolleConfig.saksbehandlerRolle)

    @BeforeEach
    fun setUp() {
        testoppsettService.opprettPerson(fagsakPerson)
        testoppsettService.opprettPerson(fagsakPersonUtenTilgang)
    }

    @Nested
    inner class Veileder {
        @BeforeEach
        fun setUp() {
            headers.setBearerAuth(lokalVeilederToken)
        }

        @Test
        fun `skal få 403 ved oppretting og ikke lagre utestengelse`() {
            val response = opprettUtestengelse(fagsakPerson.id, OpprettUtestengelseDto(fagsakPerson.id, nyPeriode))

            assertThat(response.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
            assertThat(response.body?.status).isEqualTo(Ressurs.Status.IKKE_TILGANG)
            assertThat(utestengelseRepository.findAllByFagsakPersonId(fagsakPerson.id)).isEmpty()
        }

        @Test
        fun `skal få 403 ved sletting og ikke endre utestengelse`() {
            val utestengelse = lagreUtestengelse(fagsakPerson.id)

            val response = slettUtestengelse(fagsakPerson.id, utestengelse.id)

            assertThat(response.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
            assertThat(response.body?.status).isEqualTo(Ressurs.Status.IKKE_TILGANG)
            assertThat(utestengelseRepository.findByIdOrThrow(utestengelse.id)).isEqualTo(utestengelse)
        }

        @Test
        fun `skal fortsatt kunne hente utestengelser`() {
            val utestengelse = lagreUtestengelse(fagsakPerson.id)

            val response = hentUtestengelser(fagsakPerson.id)

            assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
            assertThat(response.body?.data?.map { it.id }).containsExactly(utestengelse.id)
        }
    }

    @Nested
    inner class SaksbehandlerUtenPersontilgang {
        @BeforeEach
        fun setUp() {
            headers.setBearerAuth(saksbehandlerToken)
        }

        @Test
        fun `skal få 403 ved oppretting og ikke lagre utestengelse`() {
            val response =
                opprettUtestengelse(
                    fagsakPersonUtenTilgang.id,
                    OpprettUtestengelseDto(fagsakPersonUtenTilgang.id, nyPeriode),
                )

            assertThat(response.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
            assertThat(response.body?.status).isEqualTo(Ressurs.Status.IKKE_TILGANG)
            assertThat(utestengelseRepository.findAllByFagsakPersonId(fagsakPersonUtenTilgang.id)).isEmpty()
        }

        @Test
        fun `skal få 403 ved sletting og ikke endre utestengelse`() {
            val utestengelse = lagreUtestengelse(fagsakPersonUtenTilgang.id)

            val response = slettUtestengelse(fagsakPersonUtenTilgang.id, utestengelse.id)

            assertThat(response.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
            assertThat(response.body?.status).isEqualTo(Ressurs.Status.IKKE_TILGANG)
            assertThat(utestengelseRepository.findByIdOrThrow(utestengelse.id)).isEqualTo(utestengelse)
        }
    }

    @Nested
    inner class SaksbehandlerMedPersontilgang {
        @BeforeEach
        fun setUp() {
            headers.setBearerAuth(saksbehandlerToken)
        }

        @Test
        fun `skal kunne opprette utestengelse`() {
            val response = opprettUtestengelse(fagsakPerson.id, OpprettUtestengelseDto(fagsakPerson.id, nyPeriode))

            assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
            val lagrede = utestengelseRepository.findAllByFagsakPersonId(fagsakPerson.id)
            assertThat(lagrede.map { it.id }).containsExactly(response.body?.data?.id)
        }

        @Test
        fun `skal kunne slette utestengelse`() {
            val utestengelse = lagreUtestengelse(fagsakPerson.id)

            val response = slettUtestengelse(fagsakPerson.id, utestengelse.id)

            assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
            assertThat(utestengelseRepository.findByIdOrThrow(utestengelse.id).slettet).isTrue()
        }
    }

    private fun lagreUtestengelse(fagsakPersonId: UUID): Utestengelse {
        val utestengelse =
            utestengelseRepository.insert(
                Utestengelse(fagsakPersonId = fagsakPersonId, fom = periode.fomDato, tom = periode.tomDato),
            )
        return utestengelseRepository.findByIdOrThrow(utestengelse.id)
    }

    private fun opprettUtestengelse(
        fagsakPersonId: UUID,
        dto: OpprettUtestengelseDto,
    ): ResponseEntity<Ressurs<UtestengelseDto>> =
        testRestTemplate.exchange(
            localhost("/api/utestengelse/$fagsakPersonId"),
            HttpMethod.POST,
            HttpEntity(dto, headers),
        )

    private fun slettUtestengelse(
        fagsakPersonId: UUID,
        id: UUID,
    ): ResponseEntity<Ressurs<String>> =
        testRestTemplate.exchange(
            localhost("/api/utestengelse/$fagsakPersonId/$id"),
            HttpMethod.DELETE,
            HttpEntity<Void>(headers),
        )

    private fun hentUtestengelser(fagsakPersonId: UUID): ResponseEntity<Ressurs<List<UtestengelseDto>>> =
        testRestTemplate.exchange(
            localhost("/api/utestengelse/$fagsakPersonId"),
            HttpMethod.GET,
            HttpEntity<Void>(headers),
        )
}
