package id.koperasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import id.koperasi.auth.CurrentUser;
import id.koperasi.auth.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import tools.jackson.databind.ObjectMapper;

class AccountTest extends IntegrationTest {
    @Autowired ObjectMapper json;

    private MockHttpServletResponse send(String path, String body, CurrentUser as, MockHttpSession session) throws Exception {
        var request = post(path).with(csrf()).header("Idempotency-Key", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(body);
        if (as != null) request.with(user(as));
        if (session != null) request.session(session);
        return http.perform(request).andReturn().getResponse();
    }

    private MockHttpSession signIn(String email, String password) throws Exception {
        var result = http.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password))).andReturn();
        return result.getResponse().getStatus() == 200 ? (MockHttpSession) result.getRequest().getSession(false) : null;
    }

    private int read(String path, MockHttpSession session) throws Exception {
        return http.perform(get(path).session(session)).andReturn().getResponse().getStatus();
    }

    private static String account(String email, String role) {
        return "{\"name\":\"Rina\",\"email\":\"%s\",\"role\":\"%s\"}".formatted(email, role);
    }

    @Test
    void aNewAccountMustReplaceItsTemporaryPassword() throws Exception {
        var manager = person(Role.MANAGER);
        var email = UUID.randomUUID() + "@example.com";
        var created = send("/api/accounts", account(email.toUpperCase(), "OFFICER"), manager, null);
        assertThat(created.getStatus()).isEqualTo(200);
        var temporary = json.readTree(created.getContentAsString()).get("temporaryPassword").asString();
        assertThat(send("/api/accounts", account(email, "OFFICER"), manager, null).getStatus()).isEqualTo(409);

        var session = signIn(email, temporary);
        assertThat(read("/api/auth/me", session)).isEqualTo(200);
        assertThat(read("/api/members", session)).isEqualTo(403);
        assertThat(send("/api/auth/password", "{\"current\":\"salah\",\"password\":\"sandi-baru-1\"}", null, session).getStatus()).isEqualTo(400);

        var elsewhere = signIn(email, temporary);
        assertThat(send("/api/auth/password", "{\"current\":\"%s\",\"password\":\"sandi-baru-1\"}".formatted(temporary), null, session).getStatus()).isEqualTo(200);
        assertThat(read("/api/members", session)).isEqualTo(200);
        assertThat(read("/api/auth/me", elsewhere)).isEqualTo(401);
        assertThat(signIn(email, temporary)).isNull();
    }

    @Test
    void closingAnAccountEndsItsSessionAtOnce() throws Exception {
        var manager = person(Role.MANAGER);
        var email = UUID.randomUUID() + "@example.com";
        var created = json.readTree(send("/api/accounts", account(email, "AUDITOR"), manager, null).getContentAsString());
        var id = created.get("account").get("id").asLong();
        var session = signIn(email, created.get("temporaryPassword").asString());
        assertThat(send("/api/accounts/" + id + "/active", "{\"active\":false}", manager, null).getStatus()).isEqualTo(200);
        assertThat(read("/api/auth/me", session)).isEqualTo(401);
        assertThat(signIn(email, created.get("temporaryPassword").asString())).isNull();
        assertThat(send("/api/accounts/" + manager.id() + "/active", "{\"active\":false}", manager, null).getStatus()).isEqualTo(400);
    }

    @Test
    void memberAccountsBelongToAMember_andAuditorsNever() throws Exception {
        var manager = person(Role.MANAGER);
        assertThat(send("/api/accounts", account(UUID.randomUUID() + "@example.com", "MEMBER"), manager, null).getStatus()).isEqualTo(400);
        var auditor = "{\"name\":\"Rina\",\"email\":\"%s@example.com\",\"role\":\"AUDITOR\",\"memberId\":%d}".formatted(UUID.randomUUID(), manager.memberId());
        assertThat(send("/api/accounts", auditor, manager, null).getStatus()).isEqualTo(400);
    }

    @Test
    void newMembersGetTheirOwnNumber_evenAtTheSameMoment() throws Exception {
        var officer = person(Role.OFFICER);
        var tag = UUID.randomUUID().toString();
        var errors = together(10, () -> send("/api/members", "{\"name\":\"%s\",\"department\":\"Gudang\"}".formatted(tag), officer, null).getStatus() == 200 ? null : fail());
        assertThat(errors).containsOnlyNulls();
        var numbers = jdbc.sql("select number from members where name = ?").param(tag).query(String.class).list();
        assertThat(numbers).hasSize(10).doesNotHaveDuplicates().allMatch(number -> number.matches("A-\\d{3,}"));
    }

    private static Object fail() {
        throw new AssertionError("the request was refused");
    }
}
