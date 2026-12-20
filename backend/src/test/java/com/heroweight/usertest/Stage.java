package com.heroweight.usertest;

import com.heroweight.platform.Ids;
import com.heroweight.platform.jobs.FailedEventsJob;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Plays what the prepared players did, in the order it happened. Every step has a moment in the
 * past. The stage sets the service's clock to it, calls the API the way the app would, and waits
 * until every module has heard of it before the next step. So nothing is written past the rules: a
 * player with five weeks of training has trained for five weeks, as far as every module can tell.
 */
final class Stage {

    private record Step(Instant at, long order, Runnable action) {}

    /** One set as it is logged, before it has an id and a moment. */
    record SetOf(String exercise, Integer reps, Double weightKg, Integer seconds) {}

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    /** How far apart the sets of a workout are. Far enough to count as logged while training. */
    private static final int SECONDS_APART = 100;

    final TestApi api;
    final Instant now;
    final ZoneId zone;
    final LocalDate today;
    final JdbcTemplate jdbc;

    private final MovableClock clock;
    private final FailedEventsJob failedEvents;
    private final Runnable weeklyReports;
    private final HttpClient http = HttpClient.newHttpClient();
    private final PriorityQueue<Step> steps =
            new PriorityQueue<>(Comparator.comparing(Step::at).thenComparingLong(Step::order));
    private final Map<String, String> exercises = new HashMap<>();
    private long order;

    /**
     * @param now the moment the preparation ends at, and the test sitting starts
     * @param zone where the players are, which decides what is "today" for them
     */
    Stage(
            int port,
            RecordingMailer mailer,
            MovableClock clock,
            JdbcTemplate jdbc,
            FailedEventsJob failedEvents,
            Runnable weeklyReports,
            Instant now,
            ZoneId zone) {
        this.api = new TestApi(port, mailer);
        this.clock = clock;
        this.jdbc = jdbc;
        this.failedEvents = failedEvents;
        this.weeklyReports = weeklyReports;
        this.now = now;
        this.zone = zone;
        this.today = LocalDate.ofInstant(now, zone);
    }

    /** A time of day, this many days before the sitting. */
    Instant daysAgo(int days, int hour, int minute) {
        return on(today.minusDays(days), hour, minute);
    }

    Instant on(LocalDate day, int hour, int minute) {
        return day.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant();
    }

    Instant minutesAgo(int minutes) {
        return now.minus(Duration.ofMinutes(minutes));
    }

    /** Puts a step into the story. Steps of the same moment happen in the order they were put in. */
    void at(Instant moment, Runnable action) {
        if (moment.isAfter(now)) {
            throw new IllegalArgumentException("a step at " + moment + " is after the sitting begins, at " + now);
        }
        steps.add(new Step(moment, order++, action));
    }

    /** Plays the whole story and leaves the clock at the moment the sitting begins. */
    void play() {
        clock.startAt(steps.element().at());
        while (!steps.isEmpty()) {
            Step step = steps.poll();
            clock.moveTo(step.at());
            step.action().run();
            settle();
        }
        clock.moveTo(now);
    }

    /** Writes the weekly reports that are due by now, as the job of the service does every minute. */
    void writeReports() {
        weeklyReports.run();
    }

    /** Waits until no event between the modules is on its way any more. */
    private void settle() {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        while (true) {
            Map<String, Object> waiting = jdbc.queryForMap("select count(*) as events,"
                    + " count(*) filter (where status = 'FAILED') as failed from event_publication");
            if ((Long) waiting.get("events") == 0) {
                return;
            }
            if (waiting.get("events").equals(waiting.get("failed"))) {
                // One overtook the other. The service hands it out again once a minute.
                failedEvents.run();
            }
            if (System.nanoTime() > deadline) {
                throw new AssertionError("events that were never handled: "
                        + jdbc.queryForList("select listener_id, status, serialized_event from event_publication"));
            }
            pause(3);
        }
    }

    /** Waits for something the service does on a thread of its own. */
    void await(String what, BooleanSupplier condition) {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("waited in vain for " + what);
            }
            pause(5);
        }
    }

    /** The answer to a request that must work. */
    static Reply ok(Reply reply) {
        if (reply.status() < 200 || reply.status() > 299) {
            throw new AssertionError("refused: " + reply.status() + " " + reply.body());
        }
        return reply;
    }

    static String newId() {
        return Ids.newId().toString();
    }

    /**
     * Logs a workout that ends now, its sets a good minute and a half apart, and returns its id.
     *
     * @param secondsApart how far apart the sets are
     */
    String train(SignedIn player, String name, int secondsApart, List<SetOf> sets) {
        Instant finishedAt = clock.instant();
        Instant startedAt = finishedAt.minusSeconds((long) secondsApart * (sets.size() + 1));
        List<Map<String, Object>> logged = new ArrayList<>();
        for (int i = 0; i < sets.size(); i++) {
            SetOf set = sets.get(i);
            Map<String, Object> body = new HashMap<>();
            body.put("id", newId());
            body.put("exerciseId", exercise(player, set.exercise()));
            body.put("performedAt", startedAt.plusSeconds((long) secondsApart * (i + 1)).toString());
            if (set.reps() != null) {
                body.put("reps", set.reps());
            }
            if (set.weightKg() != null) {
                body.put("weightKg", set.weightKg());
            }
            if (set.seconds() != null) {
                body.put("durationSeconds", set.seconds());
            }
            logged.add(body);
        }
        String id = newId();
        ok(api.put(
                "/api/v1/workouts/" + id,
                Map.of(
                        "name", name,
                        "startedAt", startedAt.toString(),
                        "finishedAt", finishedAt.toString(),
                        "sets", logged),
                player.accessToken()));
        return id;
    }

    String train(SignedIn player, String name, List<SetOf> sets) {
        return train(player, name, SECONDS_APART, sets);
    }

    String exercise(SignedIn player, String slug) {
        if (exercises.isEmpty()) {
            for (JsonNode one : ok(api.get("/api/v1/exercises", player.accessToken())).body()) {
                exercises.put(one.get("slug").asString(), one.get("id").asString());
            }
        }
        String id = exercises.get(slug);
        if (id == null) {
            throw new IllegalArgumentException("no exercise " + slug);
        }
        return id;
    }

    /** Uploads the proof video as this player and waits for its check. Returns its id. */
    String upload(SignedIn player) {
        byte[] file = PreparationConfiguration.resource(PreparationConfiguration.PROOF);
        String id = newId();
        Reply started = ok(api.put(
                "/api/v1/media/videos/" + id,
                Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", file.length),
                player.accessToken()));
        put(started.body().get("parts").get(0).get("url").asString(), file);
        ok(api.post("/api/v1/media/videos/" + id + "/completion", null, player.accessToken()));
        await(
                "the check of a video",
                () -> jdbc.queryForObject("select status from video where id = ?::uuid", String.class, id)
                        .equals("READY"));
        return id;
    }

    private void put(String url, byte[] body) {
        try {
            int status = http.send(
                            HttpRequest.newBuilder(URI.create(url))
                                    .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
                                    .build(),
                            HttpResponse.BodyHandlers.discarding())
                    .statusCode();
            if (status != 200) {
                throw new AssertionError("the object store refused a part: " + status);
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
