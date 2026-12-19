package com.heroweight.integrity.assessment;

import com.heroweight.integrity.assessment.WorkoutAssessmentRepository.Tally;
import com.heroweight.integrity.rules.IntegrityRules;
import java.util.List;

/**
 * The trust score: one number between 0 and 100 for how a player's workouts have fared with the
 * plausibility rules so far. It is not stored. It is worked out from the player's assessments with
 * the rules in force, so changing a weight needs no rewrite. It never keeps anyone from logging; all
 * it does is decide how readily an unusual workout is held.
 */
final class Trust {

    private Trust() {}

    static int score(IntegrityRules.Trust rules, List<Tally> tallies) {
        long score = rules.start();
        for (Tally tally : tallies) {
            score += tally.workouts() * weight(rules, tally.status(), tally.severity());
        }
        return (int) Math.clamp(score, 0L, 100L);
    }

    private static int weight(IntegrityRules.Trust rules, AssessmentStatus status, Severity severity) {
        return switch (status) {
            case CLEAR -> rules.clean();
            // A note says nothing against the player; a warning does.
            case FLAGGED -> severity == null || severity == Severity.INFO ? rules.clean() : rules.warning();
            case HELD -> rules.held();
            case APPROVED -> rules.approved();
            // XP that was taken back says what a refused hold says, only later.
            case REJECTED, REVOKED -> rules.rejected();
            case UNSEEN -> 0;
        };
    }
}
