package no.nav.familie.ef.sak.repository

import no.nav.familie.ef.sak.OppslagSpringRunnerTest
import no.nav.familie.ef.sak.behandling.BehandlingRepository
import no.nav.familie.ef.sak.brev.VedtaksbrevRepository
import no.nav.familie.ef.sak.brev.domain.Vedtaksbrev
import no.nav.familie.ef.sak.felles.domain.Fil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class VedtaksbrevRepositoryTest : OppslagSpringRunnerTest() {
    @Autowired
    private lateinit var vedtaksbrevRepository: VedtaksbrevRepository

    @Autowired
    private lateinit var behandlingRepository: BehandlingRepository

    @Test
    internal fun findByBehandlingId() {
        val fagsak = testoppsettService.lagreFagsak(fagsak())
        val behandling = behandlingRepository.insert(behandling(fagsak))
        val vedtaksbrev =
            Vedtaksbrev(
                behandlingId = behandling.id,
                saksbehandlerHtml = "",
                brevmal = "brevmalnavn",
                saksbehandlersignatur = "Sakliga Behandlersen",
                besluttersignatur = "",
                beslutterPdf = null,
                enhet = "",
                saksbehandlerident = "",
                beslutterident = "",
            )

        vedtaksbrevRepository.insert(vedtaksbrev)

        assertThat(vedtaksbrevRepository.findById(behandling.id).get()).isEqualTo(vedtaksbrev)
    }

    @Test
    fun `skal opprette saksbehandlerbrev med alle felt`() {
        val brev = saksbehandlerbrev(lagreBehandling())

        lagreSaksbehandlerbrev(brev)

        assertThat(vedtaksbrevRepository.findByIdOrThrow(brev.behandlingId)).isEqualTo(brev)
    }

    @Test
    fun `skal erstatte saksbehandlerbrev og nullstille beslutterfelt`() {
        val brev = saksbehandlerbrev(lagreBehandling())
        vedtaksbrevRepository.insert(
            brev.copy(
                besluttersignatur = "Beslutter",
                beslutterPdf = Fil(byteArrayOf(1, 2)),
                beslutterident = "B123456",
                besluttetTid = brev.opprettetTid,
            ),
        )
        val oppdatertBrev =
            brev.copy(
                saksbehandlerHtml = "Ny HTML",
                brevmal = "ny mal",
                saksbehandlersignatur = "Ny saksbehandler",
                enhet = "Ny enhet",
                saksbehandlerident = "Z654321",
                opprettetTid = brev.opprettetTid!!.plusMinutes(1),
            )

        lagreSaksbehandlerbrev(oppdatertBrev)

        assertThat(vedtaksbrevRepository.findByIdOrThrow(brev.behandlingId)).isEqualTo(oppdatertBrev)
    }

    @Test
    fun `skal tillate samtidige førstegangslagringer av samme vedtaksbrev`() {
        val behandlingId = lagreBehandling()
        val brev = listOf(saksbehandlerbrev(behandlingId), saksbehandlerbrev(behandlingId).copy(saksbehandlerHtml = "Annen HTML"))
        val klare = CountDownLatch(2)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val lagringer =
                brev.map {
                    executor.submit {
                        klare.countDown()
                        check(start.await(10, TimeUnit.SECONDS))
                        lagreSaksbehandlerbrev(it)
                    }
                }
            assertThat(klare.await(10, TimeUnit.SECONDS)).isTrue()
            start.countDown()
            lagringer.forEach { it.get(10, TimeUnit.SECONDS) }

            assertThat(vedtaksbrevRepository.findByIdOrThrow(behandlingId)).isIn(brev)
        } finally {
            start.countDown()
            executor.shutdownNow()
            check(executor.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    private fun lagreBehandling(): UUID {
        val fagsak = testoppsettService.lagreFagsak(fagsak())
        return behandlingRepository.insert(behandling(fagsak)).id
    }

    private fun saksbehandlerbrev(behandlingId: UUID) =
        Vedtaksbrev(
            behandlingId = behandlingId,
            saksbehandlerHtml = "HTML",
            brevmal = "brevmal",
            saksbehandlersignatur = "Saksbehandler",
            enhet = "Enhet",
            saksbehandlerident = "Z123456",
            opprettetTid = LocalDateTime.of(2026, 12, 7, 10, 0),
        )

    private fun lagreSaksbehandlerbrev(brev: Vedtaksbrev) {
        vedtaksbrevRepository.upsertSaksbehandlerbrev(
            behandlingId = brev.behandlingId,
            saksbehandlerHtml = brev.saksbehandlerHtml!!,
            brevmal = brev.brevmal,
            saksbehandlersignatur = brev.saksbehandlersignatur,
            enhet = brev.enhet!!,
            saksbehandlerident = brev.saksbehandlerident,
            opprettetTid = brev.opprettetTid!!,
        )
    }
}
