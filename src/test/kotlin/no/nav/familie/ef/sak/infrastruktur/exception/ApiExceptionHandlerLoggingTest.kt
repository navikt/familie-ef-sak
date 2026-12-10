package no.nav.familie.ef.sak.infrastruktur.exception

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus

internal class ApiExceptionHandlerLoggingTest {
    @Test
    internal fun `vanlig logg skal ikke inneholde feilmeldinger eller stacktrace fra håndterte feil`() {
        val handler = ApiExceptionHandler(mockk())
        val logger = LoggerFactory.getLogger(ApiExceptionHandler::class.java) as Logger
        val logg = ListAppender<ILoggingEvent>()
        val brukermelding = "Mangler vedlegget Testdokument om familiesituasjon"
        val feilmelding = "Kunne ikke hente saksopplysninger for TESTPERSONIDENT"
        logg.start()
        logger.addAppender(logg)

        try {
            val brukerfeil = handler.handleThrowable(ApiFeil(brukermelding, HttpStatus.BAD_REQUEST))
            val feil = handler.handleThrowable(Feil(message = feilmelding, frontendFeilmelding = "Kunne ikke hente dokumentet"))

            assertThat(brukerfeil.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
            assertThat(brukerfeil.body?.frontendFeilmelding).isEqualTo(brukermelding)
            assertThat(feil.statusCode).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            assertThat(feil.body?.frontendFeilmelding).isEqualTo("Kunne ikke hente dokumentet")
            assertThat(logg.list).hasSize(2).allSatisfy {
                assertThat(it.formattedMessage).doesNotContain(brukermelding, feilmelding)
                assertThat(it.throwableProxy).isNull()
            }
        } finally {
            logger.detachAppender(logg)
            logg.stop()
        }
    }
}
