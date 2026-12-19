package com.heroweight.platform.web;

import com.heroweight.platform.HeroWeightProperties;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
class WebConfig {

    /** Name of the security scheme in the OpenAPI document. Secured operations refer to it. */
    static final String BEARER_SCHEME = "accessToken";

    private final HeroWeightProperties properties;

    WebConfig(HeroWeightProperties properties) {
        this.properties = properties;
    }

    /**
     * Which browser origins may call the API. The security filter chain applies it, so a preflight
     * request is answered before authentication is asked for.
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        List<String> origins = properties.web().corsAllowedOriginPatterns();
        if (!origins.isEmpty()) {
            CorsConfiguration cors = new CorsConfiguration();
            cors.setAllowedOriginPatterns(origins);
            cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
            cors.setAllowedHeaders(List.of("*"));
            cors.setExposedHeaders(List.of(LogContextFilter.REQUEST_ID_HEADER));
            source.registerCorsConfiguration("/api/**", cors);
        }
        return source;
    }

    /**
     * Title, version and server are fixed so the generated document only changes when the API does.
     */
    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("HeroWeight API").version("v1"))
                .servers(List.of(new Server().url("/")))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_SCHEME,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
