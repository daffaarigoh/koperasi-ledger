package id.koperasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import id.koperasi.report.ReportService;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

/** Its own property gives this class a database of its own, which starts without any account. */
@TestPropertySource(properties = "app.test=setup")
class SetupTest extends IntegrationTest {
    @Autowired ReportService reports;

    private String state() throws Exception {
        return http.perform(get("/api/setup")).andReturn().getResponse().getContentAsString();
    }

    private int send(String path, String body) throws Exception {
        return http.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
    }

    @Test
    void createsTheFirstManagerExactlyOnce() throws Exception {
        assertThat(state()).contains("\"needed\":true");
        assertThat(send("/api/setup", "{\"cooperative\":\"Koperasi Tes\",\"name\":\"Rina\",\"email\":\"rina\",\"password\":\"pendek\",\"capital\":-1}")).isEqualTo(400);

        var body = "{\"cooperative\":\"Koperasi Tes\",\"name\":\"Rina\",\"email\":\"Rina@example.com\",\"password\":\"rahasia-tes\",\"capital\":1000000}";
        var answers = new ConcurrentLinkedQueue<Integer>();
        together(8, () -> answers.add(send("/api/setup", body)));
        assertThat(List.copyOf(answers)).hasSize(8).containsOnlyOnce(200).containsOnly(200, 409);

        assertThat(state()).contains("\"needed\":false", "Koperasi Tes");
        assertThat(send("/api/auth/login", "{\"email\":\"rina@example.com\",\"password\":\"rahasia-tes\"}")).isEqualTo(200);
        assertThat(reports.trialBalance(TODAY).totalDebit()).isEqualTo(1_000_000);
    }
}
