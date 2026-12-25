package id.koperasi.common;

import io.swagger.v3.oas.models.media.Schema;
import java.util.ArrayList;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Configuration
class WebConfig {
    /** Records always send every field, so the generated TypeScript types do not need to treat them as missing. */
    @Bean
    OpenApiCustomizer allFieldsRequired() {
        return api -> api.getComponents().getSchemas().values().forEach(schema -> {
            Schema<?> typed = schema;
            if (typed.getProperties() != null) typed.setRequired(new ArrayList<>(typed.getProperties().keySet()));
        });
    }
}

/** Opens the web app for its own page addresses, such as /pinjaman/12. */
@Controller
class WebApp {
    @GetMapping({"/{page:[a-z-]+}", "/{page:(?!api|v3|actuator)[a-z-]+}/{id:[a-z0-9-]+}"})
    String page() {
        return "forward:/index.html";
    }
}
