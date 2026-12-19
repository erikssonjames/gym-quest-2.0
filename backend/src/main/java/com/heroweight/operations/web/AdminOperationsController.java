package com.heroweight.operations.web;

import com.heroweight.operations.status.Operations;
import com.heroweight.operations.web.OperationsDtos.OperationsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** How the service is doing, for the people who run it. Everything under /api/v1/admin requires the admin role. */
@RestController
@RequestMapping("/api/v1/admin/operations")
@Tag(name = "admin")
@SecurityRequirement(name = "accessToken")
class AdminOperationsController {

    private final Operations operations;

    AdminOperationsController(Operations operations) {
        this.operations = operations;
    }

    @GetMapping
    @Operation(
            operationId = "getOperations",
            summary = "How the service itself is doing",
            description = "What the data health checks found when they last ran, how every scheduled job last "
                    + "fared, the events between modules that are still unhandled, and the size of the review "
                    + "queue and of the database. Nothing here is repaired by the service: a finding is for a "
                    + "person to look at.")
    OperationsResponse get() {
        return OperationsResponse.of(operations.overview());
    }

    @PostMapping("/checks")
    @Operation(
            operationId = "runDataChecks",
            summary = "Run the data health checks now",
            description = "Runs every check, which otherwise happens once an hour, and answers with how the "
                    + "service is doing afterwards. It reads a lot and changes nothing but what the checks found.")
    OperationsResponse runChecks() {
        return OperationsResponse.of(operations.check());
    }
}
