package com.heroweight.records.leaderboard;

import com.heroweight.records.Measure;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A leaderboard as a migration stored it: one exercise, the measure it is ranked by, and the
 * standard a video has to meet. The service only reads these rows. A board is not edited once
 * players are on it; a new standard is a new board.
 */
@Entity
@Table(name = "record_board")
public class RecordBoard {

    @Id
    private String id;

    private UUID exerciseId;

    @Enumerated(EnumType.STRING)
    private Measure measure;

    private int position;
    private String standard;
    private Instant retiredAt;

    protected RecordBoard() {}

    /** A name, not a number: {@code bench-press}. */
    public String getId() {
        return id;
    }

    public UUID getExerciseId() {
        return exerciseId;
    }

    /** What it ranks by. */
    public Measure getMeasure() {
        return measure;
    }

    public int getPosition() {
        return position;
    }

    /** What the video has to show. */
    public String getStandard() {
        return standard;
    }

    public boolean isActive(Instant now) {
        return retiredAt == null || retiredAt.isAfter(now);
    }
}
