package id.koperasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.koperasi.auth.CurrentUser;
import id.koperasi.auth.Role;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;

class AccessTest extends IntegrationTest {
    @Autowired PasswordEncoder passwords;

    private int call(CurrentUser user, String method, String path) throws Exception {
        var request = request(HttpMethod.valueOf(method), path).with(csrf()).header("Idempotency-Key", UUID.randomUUID())
            .contentType(MediaType.APPLICATION_JSON).content("{}");
        if (user != null) request.with(user(user));
        return http.perform(request).andReturn().getResponse().getStatus();
    }

    /** Every endpoint against every role. Ids do not exist and bodies are empty, so an allowed call ends in another error than 403. */
    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', textBlock = """
        GET  | /api/members                                                | OFFICER MANAGER AUDITOR
        GET  | /api/members/0                                              | OFFICER MANAGER AUDITOR
        GET  | /api/members/0/statement.pdf?from=2027-01-01&to=2027-02-01  | OFFICER MANAGER AUDITOR
        POST | /api/members                                                | OFFICER
        GET  | /api/accounts                                               | MANAGER
        POST | /api/accounts                                               | MANAGER
        POST | /api/accounts/0/password                                    | MANAGER
        POST | /api/accounts/0/active                                      | MANAGER
        POST | /api/members/0/deposits                                     | OFFICER
        POST | /api/members/0/withdrawals                                  | OFFICER
        GET  | /api/loans                                                  | OFFICER MANAGER AUDITOR
        GET  | /api/loans/0                                                | MEMBER OFFICER MANAGER AUDITOR
        POST | /api/loans                                                  | MEMBER OFFICER MANAGER AUDITOR
        POST | /api/loans/simulation                                       | MEMBER OFFICER MANAGER AUDITOR
        POST | /api/loans/0/check                                          | OFFICER
        POST | /api/loans/0/approve                                        | MANAGER
        POST | /api/loans/0/reject                                         | OFFICER MANAGER
        POST | /api/loans/0/disburse                                       | OFFICER
        POST | /api/loans/0/payments                                       | OFFICER
        GET  | /api/journals                                               | MANAGER AUDITOR
        GET  | /api/journals/0                                             | MANAGER AUDITOR
        POST | /api/journals/0/reverse                                     | MANAGER
        GET  | /api/reports/trial-balance                                  | MANAGER AUDITOR
        GET  | /api/reports/arrears                                        | OFFICER MANAGER AUDITOR
        GET  | /api/audit                                                  | MANAGER AUDITOR
        GET  | /api/me/member                                              | MEMBER OFFICER MANAGER
        GET  | /api/auth/me                                                | MEMBER OFFICER MANAGER AUDITOR
        """)
    void eachRoleOnlyReachesItsOwnEndpoints(String method, String path, String allowed) throws Exception {
        assertThat(call(null, method, path)).isEqualTo(401);
        for (var role : Role.values()) {
            // With @Valid bodies the 400 may come first, so the forbidden roles are checked with a body that passes below.
            var isAllowed = Arrays.asList(allowed.split(" ")).contains(role.name());
            var status = call(person(role), method, path);
            if (isAllowed) assertThat(status).as(role.name()).isNotIn(401, 403, 500);
            else assertThat(status).as(role.name()).isIn(400, 403);
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        /api/members/0/deposits    | {"type":"VOLUNTARY","amount":5000} | OFFICER
        /api/members/0/withdrawals | {"amount":5000}                    | OFFICER
        /api/loans/0/check         | {"note":"Baik"}                    | OFFICER
        /api/loans/0/approve       | {}                                 | MANAGER
        /api/loans/0/reject        | {"reason":"Tidak"}                 | OFFICER MANAGER
        /api/loans/0/disburse      | {}                                 | OFFICER
        /api/loans/0/payments      | {"amount":5000}                    | OFFICER
        /api/journals/0/reverse    | {"reason":"Salah"}                 | MANAGER
        /api/accounts/0/active     | {"active":true}                    | MANAGER
        /api/accounts/0/password   | {}                                 | MANAGER
        """)
    void onlyTheRightRoleCanChangeAnything(String path, String body, String allowed) throws Exception {
        for (var role : Role.values()) {
            var expected = Arrays.asList(allowed.split(" ")).contains(role.name()) ? 404 : 403;
            http.perform(post(path).with(csrf()).with(user(person(role))).header("Idempotency-Key", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().is(expected));
        }
    }

    @Test
    void membersOnlySeeTheirOwnLoan() throws Exception {
        var officer = person(Role.OFFICER);
        var member = saver(officer);
        var id = submitted(member);
        http.perform(get("/api/loans/" + id).with(user(member))).andExpect(status().isOk());
        http.perform(get("/api/loans/" + id).with(user(person(Role.MEMBER)))).andExpect(status().isNotFound());
    }

    @Test
    void changesNeedACsrfToken() throws Exception {
        http.perform(post("/api/loans/simulation").with(user(person(Role.MEMBER))).contentType(MediaType.APPLICATION_JSON)
            .content("{\"amount\":1000000,\"months\":3,\"method\":\"FLAT\"}")).andExpect(status().isForbidden());
    }

    @Test
    void theStatementIsAPdf() throws Exception {
        var member = saver(person(Role.OFFICER));
        var pdf = http.perform(get("/api/me/statement.pdf?from=" + TODAY.minusDays(1) + "&to=" + TODAY).with(user(member)))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF)).andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    void signsInAndOutAndSlowsDownGuessing() throws Exception {
        var person = person(Role.OFFICER);
        jdbc.sql("update users set password_hash = ? where id = ?").params(passwords.encode("rahasia-tes"), person.id()).update();
        var login = "{\"email\":\"" + person.email().toUpperCase() + "\",\"password\":\"%s\"}";
        var result = http.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(login.formatted("rahasia-tes")))
            .andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("OFFICER").doesNotContain("asswordHash", "rahasia-tes", "bcrypt");
        var session = (MockHttpSession) result.getRequest().getSession(false);
        http.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
        http.perform(post("/api/auth/logout").with(csrf()).session(session)).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();

        for (int i = 0; i < 9; i++) {
            http.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(login.formatted("tebakan")))
                .andExpect(status().isUnauthorized());
        }
        http.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(login.formatted("rahasia-tes")))
            .andExpect(status().isTooManyRequests());
    }
}
