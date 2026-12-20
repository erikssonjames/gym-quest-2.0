package com.heroweight.support;

import com.heroweight.coach.ai.Brief;
import com.heroweight.coach.ai.Coach;
import com.heroweight.coach.ai.CoachFailure;
import com.heroweight.coach.ai.Suggestion;
import com.heroweight.coach.ai.Suggestion.Line;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Plays the AI in tests. What it answers is scripted by the player's wish, and it keeps what it was
 * told, so a test can read what would have left the server.
 *
 * <p>A wish with {@code no-answer}, {@code declined} or {@code broken} in it fails that way,
 * {@code nonsense} gets a workout full of mistakes, and {@code wait} gets no answer before
 * {@link #release}. Anything else gets bench presses and a plank.
 */
public class ScriptedCoach implements Coach {

    private final Map<String, Brief> briefs = new ConcurrentHashMap<>();
    private final Map<String, CountDownLatch> waiting = new ConcurrentHashMap<>();

    @Override
    public Answer suggest(Brief brief) {
        String wish = brief.wish() == null ? "" : brief.wish();
        briefs.put(wish, brief);
        if (wish.contains("no-answer")) {
            throw new CoachFailure(CoachFailure.Reason.NO_ANSWER, false, "scripted", null);
        }
        if (wish.contains("declined")) {
            throw new CoachFailure(CoachFailure.Reason.DECLINED, false, "scripted", null);
        }
        if (wish.contains("broken")) {
            throw new IllegalStateException("scripted");
        }
        if (wish.contains("wait")) {
            await(wish);
        }
        Suggestion suggestion = wish.contains("nonsense")
                ? new Suggestion(
                        "  ",
                        "Because.",
                        List.of(
                                new Line("unicorn-curl", 3, 10),
                                new Line("bench-press", 900, 0),
                                new Line("bench-press", 3, 10),
                                new Line("plank", -1, 100_000)))
                : new Suggestion(
                        "Push day",
                        "It fits the time you have.",
                        List.of(new Line("bench-press", 4, 8), new Line("plank", 3, 45)));
        return new Answer(suggestion, "scripted", 1500, 300);
    }

    /** What the AI was told with this wish. Wishes are the test's own, so it picks one nobody else uses. */
    public Brief briefWith(String wish) {
        return briefs.get(wish);
    }

    public void release(String wish) {
        latch(wish).countDown();
    }

    private void await(String wish) {
        try {
            latch(wish).await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private CountDownLatch latch(String wish) {
        return waiting.computeIfAbsent(wish, key -> new CountDownLatch(1));
    }
}
