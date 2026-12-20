package com.heroweight.training;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.SignedIn;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** What training tells the modules that ask it: which exercises there are, and what was done lately. */
@ApiIntegrationTest
class TrainingForOthersTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    Exercises exercises;

    @Autowired
    RecentTraining recent;

    @Test
    void theSetsOfAnExerciseAreCountedOverTheWorkoutsSinceThen() {
        TestApi api = new TestApi(port, mailer);
        SignedIn player = api.register(newEmail());
        SignedIn other = api.register(newEmail());
        UUID bench = idOf("bench-press");
        UUID pullUp = idOf("pull-up");
        Instant now = Instant.now();
        finish(api, player, now.minus(Duration.ofHours(3)), bench);
        finish(api, player, now.minus(Duration.ofHours(1)), pullUp, bench, pullUp, pullUp);
        finish(api, other, now.minus(Duration.ofHours(1)), bench);

        UUID userId = UUID.fromString(player.userId());
        assertThat(recent.since(userId, now.minus(Duration.ofDays(1))))
                .containsExactly(new RecentTraining.Done(pullUp, 3), new RecentTraining.Done(bench, 2));
        assertThat(recent.since(userId, now.minus(Duration.ofHours(2))))
                .containsExactly(new RecentTraining.Done(pullUp, 3), new RecentTraining.Done(bench, 1));
        assertThat(recent.since(userId, now)).isEmpty();
    }

    private UUID idOf(String slug) {
        return exercises.available().stream()
                .filter(exercise -> exercise.slug().equals(slug))
                .findFirst()
                .orElseThrow()
                .id();
    }

    /** A workout of one set of each of these, in this order. */
    private static void finish(TestApi api, SignedIn user, Instant finishedAt, UUID... exerciseIds) {
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(exerciseIds.length * 2L + 2));
        List<Map<String, Object>> sets = new ArrayList<>();
        for (UUID exerciseId : exerciseIds) {
            sets.add(Map.of(
                    "id", Ids.newId().toString(),
                    "exerciseId", exerciseId.toString(),
                    "reps", 8,
                    "weightKg", 10,
                    "performedAt", startedAt.plusSeconds((sets.size() + 1) * 120L).toString()));
        }
        assertThat(api.put(
                                "/api/v1/workouts/" + Ids.newId(),
                                Map.of(
                                        "startedAt", startedAt.toString(),
                                        "finishedAt", finishedAt.toString(),
                                        "sets", sets),
                                user.accessToken())
                        .status())
                .isEqualTo(200);
    }
}
