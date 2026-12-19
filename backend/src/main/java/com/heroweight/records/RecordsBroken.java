package com.heroweight.records;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A workout that counts set personal records: some of its sets beat everything its player had
 * done before it. Published when the workout starts counting, and again if it stops and starts
 * once more (a sanction that was lifted), so a listener has to cope with hearing it twice. Nothing
 * is published when the workout stops counting: {@code WorkoutDeleted} and {@code WorkoutRevoked}
 * say that.
 *
 * @param occurredAt when the workout counted as done
 * @param records one sentence per record, as a player reads it
 */
public record RecordsBroken(UUID workoutId, UUID userId, Instant occurredAt, List<String> records) {

    public RecordsBroken {
        records = List.copyOf(records);
    }
}
