package com.gymquest.platform.meta;

import com.gymquest.platform.GymQuestProperties;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What the app asks first: which backend build is this, and is my version still supported. */
@RestController
@RequestMapping("/api/v1/meta")
class MetaController {

    private final GymQuestProperties properties;

    MetaController(GymQuestProperties properties) {
        this.properties = properties;
    }

    @GetMapping
    @Operation(operationId = "getMeta", summary = "Backend build and the oldest app version it supports")
    MetaResponse getMeta() {
        return new MetaResponse(
                properties.build().version(),
                properties.build().commit(),
                properties.client().minAppVersion());
    }

    record MetaResponse(@NotNull String version, @NotNull String commit, @NotNull String minAppVersion) {}
}
