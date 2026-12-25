package id.koperasi.common;

import id.koperasi.auth.CurrentUser;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Writes who did what, in the same transaction as the change. Without the change, there is no record. */
@Component
public class Audit {
    private final JdbcClient jdbc;
    private final ObjectMapper json;

    Audit(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(CurrentUser user, String action, String entity, long entityId, Object before, Object after) {
        jdbc.sql("""
                insert into audit_log (user_id, action, entity, entity_id, before, after)
                values (?, ?, ?, ?, cast(? as jsonb), cast(? as jsonb))""")
            .params(user.id(), action, entity, entityId, text(before), text(after)).update();
    }

    private String text(Object value) {
        return value == null ? null : json.writeValueAsString(value);
    }
}
