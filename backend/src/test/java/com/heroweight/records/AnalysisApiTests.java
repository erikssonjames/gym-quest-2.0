package com.heroweight.records;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.training.Muscle;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * The analysis of a player's training as the app asks for it. A workout has to have ended recently to
 * be paid, so each is sent as one of today and then moved to the day the test is about.
 */
@ApiIntegrationTest
class AnalysisApiTests {

    private static final String REVIEWER_EMAIL = "reviewer@example.com";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    TestApi api;
    SignedIn player;
    Map<String, String> exercises;
    ZoneId zone;
    LocalDate today;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        exercises = new HashMap<>();
        for (JsonNode exercise : api.get("/api/v1/exercises", player.accessToken()).body()) {
            exercises.put(exercise.get("slug").asString(), exercise.get("id").asString());
        }
        // Where it is midday, so that no test runs across a midnight.
        int hour = Instant.now().atOffset(ZoneOffset.UTC).getHour();
        int offset = 12 - hour;
        zone = ZoneId.of(offset == 0 ? "Etc/GMT" : "Etc/GMT" + (offset > 0 ? "-" + offset : "+" + -offset));
        today = LocalDate.now(zone);
        assertThat(api.patch("/api/v1/me", Map.of("timeZone", zone.getId()), player.accessToken())
                        .status())
                .isEqualTo(200);
    }

    @Test
    void everybodyHasTheChartsOfNinetyDaysAndMayOpenWhatIsOlder() {
        String older = train(90, set("bench-press", 8, 50));
        String first = train(89, set("bench-press", 5, 20), set("bench-press", 8, 60), set("bench-press", 4, 66));
        String latest = train(0, set("bench-press", 8, 70));

        JsonNode free = history("bench-press");
        assertThat(free.get("chartsFrom").asString()).isEqualTo(today.minusDays(89).toString());
        assertThat(free.get("sessions")).extracting(AnalysisApiTests::workoutId).containsExactly(first, latest);
        // What is older is named, with nothing of it but that it was done, and opens like any workout.
        assertThat(free.get("earlier")).extracting(AnalysisApiTests::workoutId).containsExactly(older);
        assertThat(free.get("earlier").get(0).get("sets").asInt()).isEqualTo(1);
        assertThat(free.get("earlier").get(0).has("volumeKg")).isFalse();
        assertThat(api.get("/api/v1/workouts/" + older, player.accessToken()).status())
                .isEqualTo(200);
        // (60 × 8 + 66 × 4) / 12, without the warm-up of 20 kg, which is in the volume.
        assertThat(free.get("sessions").get(0).get("averageWeightKg").asDouble()).isEqualTo(62);
        assertThat(free.get("sessions").get(0).get("volumeKg").asDouble()).isEqualTo(844);

        givePlus();
        JsonNode plus = history("bench-press");
        assertThat(plus.has("chartsFrom")).isFalse();
        assertThat(plus.get("sessions")).extracting(AnalysisApiTests::workoutId).containsExactly(older, first, latest);
        assertThat(plus.get("earlier")).isEmpty();

        // When Plus ends the charts are as long as everybody's again, and nothing of the rest is gone.
        endPlus();
        assertThat(history("bench-press")).isEqualTo(free);

        // Only old sessions: no chart, and still something to open.
        move(first, 200);
        move(latest, 100);
        JsonNode old = history("bench-press");
        assertThat(old.get("sessions")).isEmpty();
        assertThat(old.get("earlier")).extracting(AnalysisApiTests::workoutId).containsExactly(first, latest, older);
    }

    @Test
    void theAnalysisIsAMembersAndAskedAgainEachTime() {
        train(0, set("bench-press", 8, 60));
        List<String> paths = List.of(
                analysis(6, 0),
                exerciseAnalysis("bench-press", 6, 0),
                "/api/v1/records/analysis/muscles/CHEST?" + period(6, 0));

        paths.forEach(path -> assertThat(get(path).code()).isEqualTo("membership_required"));
        givePlus();
        paths.forEach(path -> assertThat(get(path).status()).as(path).isEqualTo(200));
        paths.forEach(path -> assertThat(api.get(path, null).status()).isEqualTo(401));

        assertThat(get(analysis(0, 6)).code()).isEqualTo("period_invalid");
        assertThat(get(analysis(5000, 0)).code()).isEqualTo("period_invalid");
        assertThat(get(analysis(6, 0) + "&baselineFrom=" + today).code()).isEqualTo("period_invalid");
        assertThat(get("/api/v1/records/analysis?from=yesterday&to=" + today).status()).isEqualTo(400);
        assertThat(get("/api/v1/records/analysis").status()).isEqualTo(400);
        assertThat(get("/api/v1/records/analysis/muscles/HEART?" + period(6, 0)).status()).isEqualTo(400);
        assertThat(get(exerciseAnalysis("back-squat", 6, 0)).code()).isEqualTo("exercise_not_done");

        endPlus();
        paths.forEach(path -> assertThat(get(path).status()).isEqualTo(402));
    }

    @Test
    void anExerciseIsComparedWithThePeriodBefore() {
        givePlus();
        String heaviestBefore = train(45, set("bench-press", 1, 80));
        train(35, set("bench-press", 10, 60));
        train(28, set("bench-press", 10, 60), set("bench-press", 10, 60));
        train(14, set("bench-press", 10, 63));
        String latest = train(0, set("bench-press", 10, 66), set("plank", null, null, 60));

        JsonNode analysis = get(exerciseAnalysis("bench-press", 29, 0)).body();
        assertThat(analysis.get("firstDay").asString()).isEqualTo(today.minusDays(45).toString());
        assertThat(analysis.get("baseline").get("from").asString())
                .isEqualTo(today.minusDays(59).toString());
        assertThat(analysis.get("baseline").get("days").asInt()).isEqualTo(30);
        assertFigure(analysis, "SESSIONS", 3, 2, 50.0);
        assertFigure(analysis, "SESSIONS_PER_WEEK", 0.7, 0.5, 50.0);
        assertFigure(analysis, "SETS", 4, 2, 100.0);
        assertFigure(analysis, "VOLUME", 2490, 680, 266.2);
        // 2490 / 40 next to 680 / 11.
        assertFigure(analysis, "AVERAGE_WEIGHT", 62.3, 61.8, 0.8);
        assertFigure(analysis, "HEAVIEST", 66, 80, -17.5);
        // 66 × 40/30 next to 80 for one rep, and 60 × 40/30, which is as much.
        assertFigure(analysis, "ONE_REP_MAX", 88, 80, 10.0);

        // Three sessions are no trend. Over everything there are five.
        assertThat(analysis.get("trend").get("direction").asString()).isEqualTo("TOO_FEW");
        assertThat(analysis.get("trend").get("sessions").asInt()).isEqualTo(3);
        assertThat(analysis.get("trend").has("perMonth")).isFalse();
        JsonNode longer = get(exerciseAnalysis("bench-press", 59, 0)).body();
        assertThat(longer.get("trend").get("direction").asString()).isEqualTo("UP");
        assertThat(longer.get("trend").get("sessions").asInt()).isEqualTo(5);
        // Nothing was done in the sixty days before: counts are zero, and bests and averages are missing.
        assertThat(figure(longer, "SESSIONS").get("before").asInt()).isZero();
        assertThat(figure(longer, "SESSIONS").has("percent")).isFalse();
        assertThat(figure(longer, "VOLUME").get("before").asInt()).isZero();
        assertThat(figure(longer, "AVERAGE_WEIGHT").has("before")).isFalse();
        assertThat(figure(longer, "ONE_REP_MAX").has("before")).isFalse();
        assertThat(figure(longer, "ONE_REP_MAX").has("change")).isFalse();

        // The records as they fell, the latest first. 60 kg ten times is as good as 80 kg once, and beats nothing.
        assertThat(analysis.get("records"))
                .extracting(step -> step.get("measure").asString() + " " + step.get("value").asDouble())
                .containsExactly("ONE_REP_MAX 88.0", "ONE_REP_MAX 84.0", "ONE_REP_MAX 80.0", "WEIGHT 80.0");
        assertThat(analysis.get("records").get(0).get("previous").asDouble()).isEqualTo(84);
        assertThat(analysis.get("records").get(0).get("workoutId").asString()).isEqualTo(latest);
        assertThat(analysis.get("records").get(3).has("previous")).isFalse();

        // Any two periods can be compared.
        JsonNode custom = get(exerciseAnalysis("bench-press", 0, 0) + "&baselineFrom=" + today.minusDays(45)
                        + "&baselineTo=" + today.minusDays(45))
                .body();
        assertFigure(custom, "HEAVIEST", 66, 80, -17.5);

        // A deleted workout is gone from all of it, with what it set.
        assertThat(api.delete("/api/v1/workouts/" + heaviestBefore, player.accessToken()).status())
                .isEqualTo(204);
        await(() -> figure(get(exerciseAnalysis("bench-press", 29, 0)).body(), "SESSIONS").get("before").asInt() == 1);
        JsonNode after = get(exerciseAnalysis("bench-press", 29, 0)).body();
        assertFigure(after, "HEAVIEST", 66, 60, 10.0);
        assertThat(after.get("firstDay").asString()).isEqualTo(today.minusDays(35).toString());
    }

    @Test
    void aLiftIsSetAgainstTheBodyOnlyForSomebodyWhoToldTheirWeight() {
        givePlus();
        train(0, set("bench-press", 1, 100), set("pull-up", 8, 10), set("plank", null, null, 90));
        assertThat(get(exerciseAnalysis("bench-press", 6, 0)).body().has("timesBodyweight")).isFalse();

        api.put("/api/v1/me/bodyweight", Map.of("kg", 80, "consent", true), player.accessToken());
        assertThat(get(exerciseAnalysis("bench-press", 6, 0)).body().get("timesBodyweight").asDouble())
                .isEqualTo(1.25);
        assertThat(get(exerciseAnalysis("pull-up", 6, 0)).body().has("timesBodyweight")).isFalse();

        api.delete("/api/v1/me/bodyweight", player.accessToken());
        assertThat(get(exerciseAnalysis("bench-press", 6, 0)).body().has("timesBodyweight")).isFalse();

        // What an exercise without a weight on the bar is compared by.
        assertThat(get(exerciseAnalysis("plank", 6, 0)).body().get("figures"))
                .extracting(figure -> figure.get("metric").asString())
                .containsExactly("SESSIONS", "SESSIONS_PER_WEEK", "SETS", "LONGEST_HOLD");
        assertThat(get(exerciseAnalysis("pull-up", 6, 0)).body().get("figures"))
                .extracting(figure -> figure.get("metric").asString())
                .containsExactly("SESSIONS", "SESSIONS_PER_WEEK", "SETS", "MOST_REPS", "HEAVIEST");
    }

    @Test
    void aPeriodOfTrainingCountsDaysExercisesAndMuscles() {
        givePlus();
        JsonNode nothing = get(analysis(6, 0)).body();
        assertThat(nothing.has("firstDay")).isFalse();
        assertThat(figure(nothing, "SESSIONS").get("value").asInt()).isZero();
        assertThat(figure(nothing, "SESSION_MINUTES").has("value")).isFalse();
        assertThat(nothing.get("sessions")).isEmpty();
        assertThat(nothing.get("muscles")).hasSize(Muscle.values().length);

        train(8, set("bench-press", 8, 60), set("bench-press", 8, 60));
        String chest = train(3, set("bench-press", 8, 60), set("bench-press", 8, 60), set("dip", 10, null));
        String both = train(0, set("bench-press", 8, 60), set("triceps-pushdown", 12, 20));

        JsonNode analysis = get(analysis(6, 0)).body();
        assertFigure(analysis, "SESSIONS", 2, 1, 100.0);
        assertFigure(analysis, "TRAINING_DAYS", 2, 1, 100.0);
        assertFigure(analysis, "SETS", 5, 2, 150.0);
        assertFigure(analysis, "VOLUME", 1680, 960, 75.0);
        // Two minutes a set and two on top: 8 and 6 minutes, next to 6.
        assertFigure(analysis, "SESSION_MINUTES", 7, 6, 16.7);
        assertThat(analysis.get("sessions")).extracting(AnalysisApiTests::workoutId).containsExactly(chest, both);
        assertThat(analysis.get("sessions").get(0).get("day").asString())
                .isEqualTo(today.minusDays(3).toString());
        assertThat(analysis.get("weeks").asInt()).isBetween(1, 2);
        assertThat(analysis.get("weeksTrained").asInt()).isBetween(1, 2);
        assertThat(analysis.get("exercises"))
                .extracting(one -> one.get("exerciseName").asString() + " " + one.get("sessions").asInt() + " "
                        + one.get("sessionsBefore").asInt() + " " + one.get("sets").asInt())
                .containsExactly("Bench Press 2 1 3", "Dip 1 0 1", "Triceps Pushdown 1 0 1");

        JsonNode chestWork = muscle(analysis, "CHEST");
        assertThat(chestWork.get("directSets").asInt()).isEqualTo(4);
        assertThat(chestWork.get("directSetsBefore").asInt()).isEqualTo(2);
        assertThat(chestWork.get("indirectSets").asInt()).isZero();
        assertThat(chestWork.get("sessions").asInt()).isEqualTo(2);
        JsonNode triceps = muscle(analysis, "TRICEPS");
        assertThat(triceps.get("directSets").asInt()).isEqualTo(2);
        assertThat(triceps.get("indirectSets").asInt()).isEqualTo(3);
        assertThat(muscle(analysis, "CALVES").get("exercises")).isEmpty();

        // Every set behind those numbers, the latest session first.
        JsonNode sets = get("/api/v1/records/analysis/muscles/TRICEPS?" + period(6, 0)).body();
        assertThat(sets.get("directSets").asInt()).isEqualTo(2);
        assertThat(sets.get("indirectSets").asInt()).isEqualTo(3);
        assertThat(sets.get("sessions")).extracting(AnalysisApiTests::workoutId).containsExactly(both, chest);
        JsonNode latest = sets.get("sessions").get(0).get("exercises");
        assertThat(latest).extracting(one -> one.get("exerciseName").asString() + " " + one.get("direct").asBoolean())
                .containsExactly("Bench Press false", "Triceps Pushdown true");
        assertThat(latest.get(1).get("sets").get(0).get("reps").asInt()).isEqualTo(12);
        assertThat(latest.get(1).get("sets").get(0).get("weightKg").asDouble()).isEqualTo(20);

        // Another player has none of it.
        SignedIn other = player;
        player = api.register(newEmail());
        givePlus();
        assertThat(get(analysis(6, 0)).body().get("sessions")).isEmpty();
        assertThat(get("/api/v1/records/analysis/muscles/TRICEPS?" + period(6, 0)).body().get("sessions"))
                .isEmpty();
        player = other;

        assertThat(api.delete("/api/v1/workouts/" + both, player.accessToken()).status()).isEqualTo(204);
        await(() -> get(analysis(6, 0)).body().get("sessions").size() == 1);
        assertThat(muscle(get(analysis(6, 0)).body(), "TRICEPS").get("directSets").asInt()).isEqualTo(1);
    }

    @Test
    void everyMuscleOfTheCatalogIsOneThereIs() {
        Integer unknown = jdbc.queryForObject(
                "select count(*) from exercise, unnest(primary_muscles || secondary_muscles) as muscle"
                        + " where not muscle = any (?)",
                Integer.class,
                (Object) java.util.Arrays.stream(Muscle.values()).map(Enum::name).toArray(String[]::new));
        assertThat(unknown).isZero();
        assertThat(jdbc.queryForObject(
                        "select count(distinct muscle) from exercise, unnest(primary_muscles) as muscle", Integer.class))
                .as("every muscle but the adductors is what some exercise is done for")
                .isEqualTo(Muscle.values().length - 1);
    }

    /** Stores a workout of today that counts, and moves it so many days back. Returns its id. */
    @SafeVarargs
    private String train(int daysAgo, Map<String, Object>... sets) {
        Instant finishedAt = Instant.now().minus(Duration.ofMinutes(5));
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(sets.length * 2L + 2));
        List<Map<String, Object>> timed = new ArrayList<>();
        for (int i = 0; i < sets.length; i++) {
            Map<String, Object> set = new HashMap<>(sets[i]);
            set.put("id", Ids.newId().toString());
            set.put("performedAt", startedAt.plusSeconds((i + 1) * 120L).toString());
            timed.add(set);
        }
        String id = Ids.newId().toString();
        assertThat(api.put(
                                "/api/v1/workouts/" + id,
                                Map.of(
                                        "startedAt", startedAt.toString(),
                                        "finishedAt", finishedAt.toString(),
                                        "sets", timed),
                                player.accessToken())
                        .status())
                .isEqualTo(200);
        await(() -> jdbc.queryForObject(
                        "select count(*) from record_workout where id = ?::uuid and status = 'STANDING'"
                                + " and marks is not null",
                        Integer.class,
                        id)
                == 1);
        move(id, daysAgo);
        return id;
    }

    private void move(String workoutId, int daysAgo) {
        Instant noon = today.minusDays(daysAgo).atTime(11, 30).atZone(zone).toInstant();
        jdbc.update("update record_workout set occurred_at = ? where id = ?::uuid", Timestamp.from(noon), workoutId);
    }

    private Map<String, Object> set(String slug, Integer reps, Integer weightKg) {
        return set(slug, reps, weightKg, null);
    }

    private Map<String, Object> set(String slug, Integer reps, Integer weightKg, Integer seconds) {
        Map<String, Object> set = new HashMap<>();
        set.put("exerciseId", exercises.get(slug));
        if (reps != null) {
            set.put("reps", reps);
        }
        if (weightKg != null) {
            set.put("weightKg", weightKg);
        }
        if (seconds != null) {
            set.put("durationSeconds", seconds);
        }
        return set;
    }

    private Reply get(String path) {
        return api.get(path, player.accessToken());
    }

    private JsonNode history(String slug) {
        Reply history = get("/api/v1/records/exercises/" + exercises.get(slug) + "/history");
        assertThat(history.status()).isEqualTo(200);
        return history.body();
    }

    private String period(int fromDaysAgo, int toDaysAgo) {
        return "from=" + today.minusDays(fromDaysAgo) + "&to=" + today.minusDays(toDaysAgo);
    }

    private String analysis(int fromDaysAgo, int toDaysAgo) {
        return "/api/v1/records/analysis?" + period(fromDaysAgo, toDaysAgo);
    }

    private String exerciseAnalysis(String slug, int fromDaysAgo, int toDaysAgo) {
        return "/api/v1/records/exercises/" + exercises.get(slug) + "/analysis?" + period(fromDaysAgo, toDaysAgo);
    }

    private static String workoutId(JsonNode session) {
        return session.get("workoutId").asString();
    }

    private static JsonNode figure(JsonNode analysis, String metric) {
        for (JsonNode figure : analysis.get("figures")) {
            if (figure.get("metric").asString().equals(metric)) {
                return figure;
            }
        }
        throw new AssertionError("no figure " + metric);
    }

    private static void assertFigure(JsonNode analysis, String metric, double value, double before, double percent) {
        JsonNode figure = figure(analysis, metric);
        assertThat(figure.get("value").asDouble()).as(metric).isEqualTo(value);
        assertThat(figure.get("before").asDouble()).as(metric + " before").isEqualTo(before);
        assertThat(figure.get("percent").asDouble()).as(metric + " percent").isEqualTo(percent);
    }

    private static JsonNode muscle(JsonNode analysis, String name) {
        for (JsonNode muscle : analysis.get("muscles")) {
            if (muscle.get("muscle").asString().equals(name)) {
                return muscle;
            }
        }
        throw new AssertionError("no muscle " + name);
    }

    private String adminPath() {
        return "/api/v1/admin/memberships/" + player.userId();
    }

    private void givePlus() {
        // The smallest of the tiers has the analysis already.
        Map<String, Object> grant = Map.of("tier", "LITE", "until", Instant.now().plus(Duration.ofDays(30)).toString());
        assertThat(api.put(adminPath(), grant, reviewer().accessToken()).status()).isEqualTo(200);
    }

    private void endPlus() {
        assertThat(api.delete(adminPath(), reviewer().accessToken()).status()).isEqualTo(200);
    }

    /** The admin of the tests. Whichever test needs them first signs them up. */
    private SignedIn reviewer() {
        try {
            return api.login(REVIEWER_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(REVIEWER_EMAIL);
        }
    }

    private static void await(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("still not true after 5 seconds");
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}
