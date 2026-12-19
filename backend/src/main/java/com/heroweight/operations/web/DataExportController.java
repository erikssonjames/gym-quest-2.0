package com.heroweight.operations.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.operations.export.DataExport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in player's copy of their own data. It is under {@code /api/v1/me}, so a banned
 * account reaches it like the rest of its own account.
 */
@RestController
@RequestMapping("/api/v1/me/export")
@Tag(name = "me")
@SecurityRequirement(name = "accessToken")
class DataExportController {

    private final DataExport export;
    private final Clock clock;

    DataExportController(DataExport export, Clock clock) {
        this.export = export;
        this.clock = clock;
    }

    @GetMapping
    @Operation(
            operationId = "exportMyData",
            summary = "Everything HeroWeight keeps about the account, as one document",
            description = "`data` has one list of rows per kind of thing: the account, the devices, the workouts "
                    + "with their sets, the XP, the quests, the records, the posts and so on. `videoFiles` lists "
                    + "an address for each of the player's videos that works for a few minutes. Passwords and "
                    + "the hashes of tokens are left out, and so is what other players reported about the "
                    + "player. Meant to be saved as a file.")
    ResponseEntity<Map<String, Object>> export(@AuthenticationPrincipal CurrentUser caller) {
        String file = "heroweight-data-" + LocalDate.now(clock.withZone(ZoneOffset.UTC)) + ".json";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(export.of(caller.userId()));
    }
}
