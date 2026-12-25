package id.koperasi.common;

import id.koperasi.auth.CurrentUser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Runs a request once for each key. The key is saved in the same transaction as the work itself:
 * a second request with the same key waits for the first, then gets its answer.
 */
@Component
public class Idempotency {
    private final JdbcClient jdbc;
    private final ObjectMapper json;

    Idempotency(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private record Saved(String requestHash, String response) {}

    @Transactional
    public <T> T once(CurrentUser user, UUID key, Object request, Class<T> type, Supplier<T> work) {
        var hash = sha256(json.writeValueAsString(request));
        var isNew = jdbc.sql("insert into idempotency_keys (user_id, key, request_hash) values (?, ?, ?) on conflict do nothing")
            .params(user.id(), key, hash).update() == 1;
        if (!isNew) {
            var saved = jdbc.sql("select request_hash, response::text as response from idempotency_keys where user_id = ? and key = ?")
                .params(user.id(), key).query(Saved.class).single();
            if (!saved.requestHash().equals(hash)) throw Problem.conflict("Kunci permintaan ini sudah dipakai untuk hal lain.");
            return json.readValue(saved.response(), type);
        }
        var result = work.get();
        jdbc.sql("update idempotency_keys set response = cast(? as jsonb) where user_id = ? and key = ?")
            .params(json.writeValueAsString(result), user.id(), key).update();
        return result;
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
