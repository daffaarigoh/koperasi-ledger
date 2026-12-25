package id.koperasi;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class KoperasiApplication {
    static void main(String[] args) {
        SpringApplication.run(KoperasiApplication.class, args);
    }

    /** The cooperative's business day follows Jakarta time, wherever the server runs. */
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("Asia/Jakarta"));
    }
}
