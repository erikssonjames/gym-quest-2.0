package com.heroweight.operations.checks;

import com.heroweight.operations.config.OperationsProperties;
import com.heroweight.platform.HeroWeightProperties;
import com.heroweight.platform.LogKeys;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the data health checks and keeps what each last found, in {@code data_check_result}.
 *
 * <p>A check runs in a read-only transaction of its own with a time limit, so one that has grown
 * too slow says so and does not hold the others up. A check that cannot run keeps the findings of
 * its last run that worked, next to the error.
 *
 * <p>Nothing here changes a row of another module. A finding is logged, shown and alerted on, and
 * a person decides what to do about it.
 */
@Service
public class CheckRunner {

    private static final Logger log = LoggerFactory.getLogger(CheckRunner.class);

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<String>> SENTENCES = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate readOnly;
    private final OperationsProperties settings;
    private final HeroWeightProperties.Events events;
    private final Clock clock;

    CheckRunner(
            NamedParameterJdbcTemplate jdbc,
            PlatformTransactionManager transactions,
            OperationsProperties settings,
            HeroWeightProperties properties,
            Clock clock) {
        this.jdbc = jdbc;
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
        this.readOnly.setTimeout(Math.toIntExact(Math.max(1, settings.checkTimeout().toSeconds())));
        this.settings = settings;
        this.events = properties.events();
        this.clock = clock;
    }

    /** Runs every check and stores what it found. */
    public List<CheckResult> runAll() {
        List<CheckResult> results = new ArrayList<>();
        for (DataCheck check : DataChecks.all()) {
            results.add(run(check));
        }
        return results;
    }

    /** What every check found when it last ran, in the order of the catalogue. */
    public List<CheckResult> latest() {
        Map<String, CheckResult> stored = jdbc
                .query(
                        """
                        SELECT check_name, checked_at, violations, examples, failing_since, error, duration_ms
                        FROM data_check_result
                        """,
                        (row, n) -> {
                            String name = row.getString("check_name");
                            DataCheck check = DataChecks.all().stream()
                                    .filter(known -> known.name().equals(name))
                                    .findFirst()
                                    .orElse(null);
                            if (check == null) {
                                // A check that was taken out of the catalogue since.
                                return null;
                            }
                            return new CheckResult(
                                    check,
                                    row.getTimestamp("checked_at").toInstant(),
                                    row.getLong("violations"),
                                    JSON.readValue(row.getString("examples"), SENTENCES),
                                    instant(row.getTimestamp("failing_since")),
                                    row.getString("error"),
                                    row.getLong("duration_ms"));
                        })
                .stream()
                .filter(result -> result != null)
                .collect(Collectors.toMap(result -> result.check().name(), result -> result));
        return DataChecks.all().stream()
                .map(check -> stored.getOrDefault(check.name(), CheckResult.notRun(check)))
                .toList();
    }

    /**
     * Every row a check finds right now, up to a limit, without storing anything. For looking
     * closer at a check that fails, and for tests.
     */
    public List<String> find(String checkName, int limit) {
        DataCheck check = DataChecks.all().stream()
                .filter(known -> known.name().equals(checkName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No check is called " + checkName));
        return query(check, limit).refs();
    }

    private CheckResult run(DataCheck check) {
        MDC.put(LogKeys.CHECK_NAME, check.name());
        try {
            Instant now = clock.instant();
            long started = System.nanoTime();
            Found found = null;
            String error = null;
            try {
                found = query(check, settings.examplesKept());
            } catch (QueryTimeoutException | TransactionException e) {
                error = "It did not finish within " + settings.checkTimeout().toSeconds() + " seconds.";
                log.warn("data check timed out", e);
            } catch (RuntimeException e) {
                error = "It could not run: " + e.getClass().getSimpleName();
                log.error("data check could not run", e);
            }
            long took = Duration.ofNanos(System.nanoTime() - started).toMillis();
            store(check, now, found, error, took);
            if (found != null && found.total() > 0) {
                log.atWarn()
                        .addKeyValue("violations", found.total())
                        .addKeyValue("examples", found.refs())
                        .log("data check failing");
            }
            return latest().stream()
                    .filter(result -> result.check().name().equals(check.name()))
                    .findFirst()
                    .orElseThrow();
        } finally {
            MDC.remove(LogKeys.CHECK_NAME);
        }
    }

    private record Found(long total, List<String> refs) {}

    private Found query(DataCheck check, int limit) {
        Instant now = clock.instant();
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("settled", at(now.minus(settings.settleAfter())))
                .addValue("abandoned", at(now.minus(events.giveUpAfter())))
                .addValue("overdue", at(now.minus(Duration.ofHours(3))))
                .addValue("dayAgo", at(now.minus(Duration.ofHours(25))))
                .addValue("examples", limit);
        return readOnly.execute(status -> {
            long[] total = {0};
            List<String> refs = jdbc.query(
                    "SELECT ref, count(*) OVER () AS total FROM (" + check.sql() + ") found ORDER BY ref LIMIT :examples",
                    parameters,
                    (row, n) -> {
                        total[0] = row.getLong("total");
                        return row.getString("ref");
                    });
            return new Found(total[0], refs);
        });
    }

    /**
     * A run that worked replaces what was kept. One that did not keeps the old findings and adds
     * the error. {@code failing_since} stays as long as there is something to find.
     */
    private void store(DataCheck check, Instant now, Found found, String error, long took) {
        MapSqlParameterSource row = new MapSqlParameterSource()
                .addValue("name", check.name())
                .addValue("at", Timestamp.from(now))
                .addValue("error", error)
                .addValue("took", took);
        if (found == null) {
            jdbc.update(
                    """
                    INSERT INTO data_check_result (check_name, checked_at, violations, error, duration_ms)
                    VALUES (:name, :at, 0, :error, :took)
                    ON CONFLICT (check_name) DO UPDATE SET
                        checked_at = excluded.checked_at, error = excluded.error, duration_ms = excluded.duration_ms
                    """,
                    row);
            return;
        }
        row.addValue("violations", found.total())
                .addValue("examples", JSON.writeValueAsString(found.refs()))
                .addValue("failingSince", found.total() > 0 ? Timestamp.from(now) : null);
        jdbc.update(
                """
                INSERT INTO data_check_result (check_name, checked_at, violations, examples, failing_since, error,
                                               duration_ms)
                VALUES (:name, :at, :violations, :examples::jsonb, :failingSince, NULL, :took)
                ON CONFLICT (check_name) DO UPDATE SET
                    checked_at = excluded.checked_at,
                    violations = excluded.violations,
                    examples = excluded.examples,
                    failing_since = CASE
                        WHEN excluded.violations = 0 THEN NULL
                        ELSE coalesce(data_check_result.failing_since, excluded.failing_since)
                    END,
                    error = NULL,
                    duration_ms = excluded.duration_ms
                """,
                row);
    }

    private static OffsetDateTime at(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
