package no.nav.familie.ef.sak.brev

import no.nav.familie.ef.sak.brev.domain.Vedtaksbrev
import no.nav.familie.ef.sak.repository.InsertUpdateRepository
import no.nav.familie.ef.sak.repository.RepositoryInterface
import org.springframework.data.jdbc.repository.query.Modifying
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.util.UUID

@Repository
interface VedtaksbrevRepository :
    RepositoryInterface<Vedtaksbrev, UUID>,
    InsertUpdateRepository<Vedtaksbrev> {
    @Modifying
    @Query(
        """
        INSERT INTO vedtaksbrev (
            behandling_id, saksbehandler_html, brevmal, saksbehandlersignatur,
            enhet, saksbehandlerident, opprettet_tid
        ) VALUES (
            :behandlingId, :saksbehandlerHtml, :brevmal, :saksbehandlersignatur,
            :enhet, :saksbehandlerident, :opprettetTid
        )
        ON CONFLICT (behandling_id) DO UPDATE SET
            saksbehandler_html = excluded.saksbehandler_html,
            brevmal = excluded.brevmal,
            saksbehandlersignatur = excluded.saksbehandlersignatur,
            enhet = excluded.enhet,
            saksbehandlerident = excluded.saksbehandlerident,
            opprettet_tid = excluded.opprettet_tid,
            besluttersignatur = NULL,
            beslutter_pdf = NULL,
            beslutterident = NULL,
            besluttet_tid = NULL
        """,
    )
    fun upsertSaksbehandlerbrev(
        behandlingId: UUID,
        saksbehandlerHtml: String,
        brevmal: String,
        saksbehandlersignatur: String,
        enhet: String,
        saksbehandlerident: String,
        opprettetTid: LocalDateTime,
    )
}
