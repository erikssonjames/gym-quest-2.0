package com.heroweight.recap.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.membership.Memberships;
import com.heroweight.recap.web.WeeklyReportDtos.ArchiveResponse;
import com.heroweight.recap.web.WeeklyReportDtos.ReportResponse;
import com.heroweight.recap.weekly.WeeklyReports;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What the player's weeks came to. Everybody has the reports; what they are compared with is a part of Plus. */
@RestController
@RequestMapping("/api/v1/weekly-reports")
@Tag(name = "weekly-reports")
@SecurityRequirement(name = "accessToken")
class WeeklyReportController {

    private final WeeklyReports reports;
    private final Memberships memberships;

    WeeklyReportController(WeeklyReports reports, Memberships memberships) {
        this.reports = reports;
        this.memberships = memberships;
    }

    @GetMapping
    @Operation(
            operationId = "listWeeklyReports",
            summary = "The player's weekly reports, the latest first",
            description = "20 at a time. A week is the player's own, from Monday, and its report is written on the "
                    + "Monday after. A week without a session that counts has none. A report is written again when "
                    + "a session in it is deleted or a reviewer decides about one.")
    ArchiveResponse list(
            @AuthenticationPrincipal CurrentUser caller,
            @Parameter(description = "The `next` of the stretch before. Left out, the latest ones.")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate before) {
        return ArchiveResponse.of(reports.archive(caller.userId(), before));
    }

    @GetMapping("/{reportId}")
    @Operation(
            operationId = "getWeeklyReport",
            summary = "One weekly report",
            description = "What the week came to is for everybody. `insights` are a part of HeroWeight Plus, and "
                    + "missing without it. `report_not_found` for a report that is not the player's, and for one of "
                    + "a week in which nothing counts any more.")
    ReportResponse read(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID reportId) {
        return ReportResponse.of(
                reports.read(caller.userId(), reportId), memberships.isMember(caller.userId()));
    }
}
