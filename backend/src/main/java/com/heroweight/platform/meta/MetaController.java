package com.heroweight.platform.meta;

import com.heroweight.platform.HeroWeightProperties;
import com.heroweight.platform.LegalDocuments;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * What the app asks first: which backend build is this, is my version still supported, and what
 * does somebody who signs up have to be told and asked.
 */
@RestController
@RequestMapping("/api/v1/meta")
class MetaController {

    private final HeroWeightProperties properties;

    MetaController(HeroWeightProperties properties) {
        this.properties = properties;
    }

    @GetMapping
    @Operation(
            operationId = "getMeta",
            summary = "Backend build, the oldest app version it supports, and what a sign-up rests on")
    MetaResponse getMeta() {
        return new MetaResponse(
                properties.build().version(),
                properties.build().commit(),
                properties.client().minAppVersion(),
                LegalDocuments.TERMS_VERSION,
                LegalDocuments.PRIVACY_VERSION,
                properties.legal().minimumAge(),
                properties.legal().contactEmail());
    }

    record MetaResponse(
            @NotNull String version,
            @NotNull String commit,
            @NotNull String minAppVersion,
            @Schema(
                            description = "The terms in force, served at `/legal/terms`. The app sends this back "
                                    + "when a person agrees to them.")
                    @NotNull
                    String termsVersion,
            @Schema(description = "The privacy policy in force, served at `/legal/privacy`.") @NotNull
                    String privacyVersion,
            @Schema(
                            description = "The youngest a person may be to have an account, in years.",
                            requiredMode = RequiredMode.REQUIRED)
                    int minimumAge,
            @Schema(description = "Where a person reaches whoever answers for their data.") @NotNull
                    String contactEmail) {}
}
