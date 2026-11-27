package com.gymquest.platform.web;

import com.gymquest.platform.GymQuestProperties;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final GymQuestProperties properties;

    WebConfig(GymQuestProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        List<String> origins = properties.web().corsAllowedOriginPatterns();
        if (!origins.isEmpty()) {
            registry.addMapping("/api/**")
                    .allowedOriginPatterns(origins.toArray(String[]::new))
                    .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE")
                    .allowedHeaders("*")
                    .exposedHeaders(LogContextFilter.REQUEST_ID_HEADER);
        }
    }

    /**
     * Title, version and server are fixed so the generated document only changes when the API does.
     */
    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("GymQuest API").version("v1"))
                .servers(List.of(new Server().url("/")));
    }
}
