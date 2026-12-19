package com.heroweight.operations.export;

import com.heroweight.identity.UserDirectory;
import com.heroweight.media.OwnVideos;
import com.heroweight.operations.config.OperationsProperties;
import com.heroweight.platform.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Everything HeroWeight keeps about one account, as one document the player can take away: their
 * right to a copy of their data, and to carry it elsewhere ({@code docs/decisions/0037}).
 *
 * <p>It lives here because it has to read the tables of every module, which is what this module
 * is for and no other may do. It reads and changes nothing. What it reads is {@link ExportPlan}.
 * The videos themselves are not in the document: it lists an address for each that works for a
 * few minutes, which media hands out as it does to the player in the app.
 */
@Service
public class DataExport {

    private static final Logger log = LoggerFactory.getLogger(DataExport.class);

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Map<String, Object>>> ROWS = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate readOnly;
    private final UserDirectory users;
    private final OwnVideos videos;
    private final Clock clock;

    DataExport(
            NamedParameterJdbcTemplate jdbc,
            PlatformTransactionManager transactions,
            OperationsProperties settings,
            UserDirectory users,
            OwnVideos videos,
            Clock clock) {
        this.jdbc = jdbc;
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
        this.readOnly.setTimeout(Math.toIntExact(Math.max(1, settings.checkTimeout().toSeconds())));
        this.users = users;
        this.videos = videos;
        this.clock = clock;
    }

    /** The document for one account. All of it is read at one moment, so its parts fit each other. */
    public Map<String, Object> of(UUID userId) {
        if (!users.exists(userId)) {
            // A token that outlived its account.
            throw new ApiException(HttpStatus.UNAUTHORIZED, "unauthenticated", "Sign in to continue.");
        }
        Instant now = clock.instant();
        MapSqlParameterSource account = new MapSqlParameterSource("user", userId);
        Map<String, Object> data = readOnly.execute(status -> {
            Map<String, Object> parts = new LinkedHashMap<>();
            for (ExportPlan.Part part : ExportPlan.PARTS) {
                String rows = jdbc.queryForObject(
                        "SELECT coalesce(jsonb_agg(jsonb_strip_nulls(found.row)), '[]'::jsonb)::text FROM ("
                                + part.sql()
                                + ") found",
                        account,
                        String.class);
                parts.put(part.name(), JSON.readValue(rows, ROWS));
            }
            return parts;
        });

        Map<String, Object> export = new LinkedHashMap<>();
        export.put(
                "about",
                "Everything HeroWeight keeps about your account, as it was at the moment below. Times are in UTC, "
                        + "weights in kilograms. An id that is not yours names a workout, a post or another "
                        + "player. Left out: your password, which is kept in a form nobody can read back, and "
                        + "what other players reported about you or whether they blocked you.");
        export.put("exportedAt", now.toString());
        export.put("accountId", userId.toString());
        export.put("data", data);
        export.put(
                "videoFiles",
                videos.downloadsOf(userId).stream()
                        .map(video -> Map.<String, Object>of(
                                "videoId", video.videoId().toString(),
                                "url", video.url().toString(),
                                "worksUntil", video.worksUntil().toString()))
                        .toList());
        log.info("data exported");
        return export;
    }
}
