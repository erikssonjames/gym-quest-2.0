package com.heroweight.operations.checks;

import java.util.List;
import java.util.stream.Collectors;

/**
 * The data health checks, in the order they are shown.
 *
 * <p>The modules keep each other up to date with events, and every module keeps its own copy of
 * what it heard. That is what can go wrong without anybody noticing: an event that was given up
 * leaves one module knowing something the next never heard. Each check here looks for the rows
 * such a gap leaves behind. Most compare the tables of two modules, which is why they are written
 * here, as queries, and not inside any one module: see {@code docs/decisions/0031}.
 *
 * <p>A gap only counts once it is older than {@code :settled}. Until then the event may simply
 * still be on its way, or be retried.
 *
 * <p>The game was built a section at a time, and nothing goes back over what was there before a
 * module existed: a workout finished before integrity was added has no assessment and never will
 * (see the roadmap). So a check that follows a workout from one module to the next only looks at
 * what happened since the later module's first migration ran in this database.
 *
 * <p>A check that reads a table is tied to its columns. {@code DataChecksTests} runs every one of
 * them against the schema the migrations make, so a migration that breaks a check fails the build.
 */
public final class DataChecks {

    private DataChecks() {}

    /** The migrations that brought the modules a workout is followed into. */
    private static final String INTEGRITY = "11";

    private static final String QUESTS = "15";
    private static final String RECORDS = "16";

    /**
     * Every table that keeps rows about an account, and the column that says whose they are. Some
     * tables are keyed by the account's own id. A test finds every column called {@code user_id},
     * or named after one of the two players of a follow, a block or a report, and fails when one is
     * missing here. Section 12's export of a player's data reads the same list.
     */
    private static final List<String> ACCOUNT_COLUMNS = List.of(
            "workout.user_id",
            "workout_plan.user_id",
            "xp_event.user_id",
            "player_progress.user_id",
            "skill_progress.user_id",
            "workout_assessment.user_id",
            "integrity_flag.user_id",
            "exercise_record.user_id",
            "review.user_id",
            "sanction.user_id",
            "video.user_id",
            "quest_activity.user_id",
            "quest_claim.user_id",
            "quest_submission.user_id",
            "badge_award.user_id",
            "record_workout.user_id",
            "record_submission.user_id",
            "record_player.id",
            "social_player.id",
            "social_follow.follower_id",
            "social_follow.followee_id",
            "social_block.blocker_id",
            "social_block.blocked_id",
            "feed_post.user_id",
            "feed_withheld.user_id",
            "feed_reaction.user_id",
            "feed_comment.user_id",
            "social_report.reporter_id",
            "social_report.reported_user_id",
            "notification.user_id",
            "notification.actor_id",
            "notification_settings.id",
            "push_device.user_id",
            "membership.id",
            "coach_consent.id",
            "coach_draft.user_id",
            "weekly_report.user_id");

    private static final List<DataCheck> ALL = List.of(
            new DataCheck(
                    "events-handled",
                    "Every event between modules was handled within a day.",
                    """
                    SELECT substring(event_type from '[^.]+$') || ' for ' || split_part(listener_id, '.', 3)
                               || ', published ' || to_char(publication_date AT TIME ZONE 'UTC', 'YYYY-MM-DD HH24:MI')
                               || ' UTC (' || id || ')' AS ref
                    FROM event_publication
                    WHERE completion_date IS NULL AND publication_date < :abandoned
                    """),
            new DataCheck(
                    "ledger-adds-up",
                    "A player's XP, in all and in every skill, is what the rows of the ledger add up to.",
                    """
                    SELECT 'player ' || coalesce(l.user_id, p.user_id) || ': the ledger adds up to ' || coalesce(l.xp, 0)
                               || ' XP, the total kept is ' || coalesce(p.total_xp, 0) AS ref
                    FROM (SELECT user_id, sum(amount) AS xp FROM xp_event WHERE kind <> 'HOLD' GROUP BY user_id) l
                    FULL JOIN player_progress p ON p.user_id = l.user_id
                    WHERE coalesce(l.xp, 0) <> coalesce(p.total_xp, 0)
                    UNION ALL
                    SELECT 'player ' || coalesce(l.user_id, s.user_id) || ', ' || coalesce(l.skill, s.skill)
                               || ': the ledger adds up to ' || coalesce(l.xp, 0) || ' XP, the total kept is '
                               || coalesce(s.xp, 0)
                    FROM (SELECT user_id, skill, sum(amount) AS xp
                          FROM xp_event
                          WHERE kind <> 'HOLD' AND skill IS NOT NULL
                          GROUP BY user_id, skill) l
                    FULL JOIN skill_progress s ON s.user_id = l.user_id AND s.skill = l.skill
                    WHERE coalesce(l.xp, 0) <> coalesce(s.xp, 0)
                    """),
            new DataCheck(
                    "workouts-assessed",
                    "Every finished workout was assessed by integrity.",
                    """
                    SELECT 'workout ' || w.id || ' of player ' || w.user_id || ' was never assessed' AS ref
                    FROM workout w
                    WHERE w.finished_at IS NOT NULL
                      AND w.updated_at < :settled
                      AND w.updated_at >= %s
                      AND NOT EXISTS (SELECT 1 FROM workout_assessment a WHERE a.id = w.id)
                    """
                            .formatted(since(INTEGRITY))),
            new DataCheck(
                    "workouts-settled",
                    "Every assessed workout has its rows in the ledger, and is known to quests and to records.",
                    """
                    SELECT 'workout ' || a.id || ' was assessed and has no row in the ledger' AS ref
                    FROM workout_assessment a
                    WHERE a.status <> 'UNSEEN'
                      AND a.assessed_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM xp_event x WHERE x.source_type = 'WORKOUT' AND x.source_id = a.id)
                    UNION ALL
                    SELECT 'workout ' || a.id || ' was assessed and quests never heard of it'
                    FROM workout_assessment a
                    WHERE a.status <> 'UNSEEN'
                      AND a.assessed_at < :settled
                      AND a.assessed_at >= %s
                      AND NOT EXISTS (SELECT 1 FROM quest_activity q WHERE q.id = a.id)
                    UNION ALL
                    SELECT 'workout ' || a.id || ' was assessed and records never heard of it'
                    FROM workout_assessment a
                    WHERE a.status <> 'UNSEEN'
                      AND a.assessed_at < :settled
                      AND a.assessed_at >= %s
                      AND NOT EXISTS (SELECT 1 FROM record_workout r WHERE r.id = a.id)
                    UNION ALL
                    SELECT 'workout ' || r.id || ': records still wait for integrity''s word'
                    FROM record_workout r
                    WHERE r.status = 'UNASSESSED' AND r.updated_at < :settled
                    UNION ALL
                    SELECT 'workout ' || r.id || ': records were never told its sets'
                    FROM record_workout r
                    WHERE r.marks IS NULL AND r.status <> 'DELETED' AND r.updated_at < :settled
                    """
                            .formatted(since(QUESTS), since(RECORDS))),
            new DataCheck(
                    "deleted-workouts-forgotten",
                    "Nothing still counts a workout that is gone.",
                    """
                    SELECT 'workout ' || a.id || ' is gone and integrity still counts it' AS ref
                    FROM workout_assessment a
                    WHERE a.deleted_at IS NULL
                      AND a.status <> 'UNSEEN'
                      AND a.assessed_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM workout w WHERE w.id = a.id)
                    UNION ALL
                    SELECT 'workout ' || q.id || ' is gone and quests still count it'
                    FROM quest_activity q
                    WHERE q.status IN ('STANDING', 'REINSTATED', 'HELD')
                      AND q.updated_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM workout w WHERE w.id = q.id)
                    UNION ALL
                    SELECT 'workout ' || r.id || ' is gone and records still count it'
                    FROM record_workout r
                    WHERE r.status IN ('STANDING', 'REINSTATED', 'HELD', 'UNASSESSED')
                      AND r.updated_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM workout w WHERE w.id = r.id)
                    UNION ALL
                    SELECT 'workout ' || x.source_id || ' is gone and the ledger never closed it'
                    FROM (SELECT source_id
                          FROM xp_event
                          WHERE source_type = 'WORKOUT'
                          GROUP BY source_id
                          HAVING bool_and(kind <> 'REVERSAL') AND max(created_at) < :settled) x
                    WHERE NOT EXISTS (SELECT 1 FROM workout w WHERE w.id = x.source_id)
                    UNION ALL
                    SELECT 'workout ' || p.workout_id || ' is gone and post ' || p.id || ' about it is still on the feed'
                    FROM feed_post p
                    WHERE p.workout_id IS NOT NULL
                      AND p.removed_at IS NULL
                      AND p.created_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM workout w WHERE w.id = p.workout_id)
                      AND NOT EXISTS (SELECT 1 FROM feed_withheld h WHERE h.subject_id = p.workout_id)
                    """),
            new DataCheck(
                    "rewards-paid",
                    "Every claimed quest and every badge tier was paid, and every withdrawn one taken back.",
                    """
                    SELECT 'claim ' || c.id || ' of quest ' || c.quest_id || ' was never paid' AS ref
                    FROM quest_claim c
                    WHERE c.claimed_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM xp_event x WHERE x.source_type = 'QUEST' AND x.source_id = c.id)
                    UNION ALL
                    SELECT 'claim ' || c.id || ' of quest ' || c.quest_id || ' was withdrawn and its XP never taken back'
                    FROM quest_claim c
                    WHERE c.withdrawn_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM xp_event x
                                      WHERE x.source_type = 'QUEST' AND x.source_id = c.id AND x.kind = 'REVERSAL')
                    UNION ALL
                    SELECT 'tier ' || b.tier || ' of badge ' || b.badge_id || ' (' || b.id || ') was never paid'
                    FROM badge_award b
                    WHERE b.awarded_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM xp_event x WHERE x.source_type = 'BADGE' AND x.source_id = b.id)
                    UNION ALL
                    SELECT 'tier ' || b.tier || ' of badge ' || b.badge_id || ' (' || b.id
                               || ') was withdrawn and its XP never taken back'
                    FROM badge_award b
                    WHERE b.withdrawn_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM xp_event x
                                      WHERE x.source_type = 'BADGE' AND x.source_id = b.id AND x.kind = 'REVERSAL')
                    """),
            new DataCheck(
                    "reviews-asked-and-answered",
                    "Everything that waits for a reviewer is in the queue, and every decision reached what it was about.",
                    """
                    SELECT 'workout ' || a.id || ' is held and not in the review queue' AS ref
                    FROM workout_assessment a
                    WHERE a.status = 'HELD'
                      AND a.deleted_at IS NULL
                      AND a.assessed_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM review r WHERE r.kind = 'HELD_XP' AND r.subject_id = a.id)
                    UNION ALL
                    SELECT 'the decision on held workout ' || r.subject_id || ' never reached integrity'
                    FROM review r
                    JOIN workout_assessment a ON a.id = r.subject_id
                    WHERE r.kind = 'HELD_XP'
                      AND r.status IN ('APPROVED', 'REJECTED')
                      AND r.decided_at < :settled
                      AND a.status = 'HELD'
                    UNION ALL
                    SELECT 'quest video ' || s.id || ' waits and is not in the review queue'
                    FROM quest_submission s
                    WHERE s.status = 'PENDING'
                      AND s.created_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM review r WHERE r.kind = 'QUEST_VIDEO' AND r.subject_id = s.id)
                    UNION ALL
                    SELECT 'the decision on quest video ' || r.subject_id || ' never reached quests'
                    FROM review r
                    JOIN quest_submission s ON s.id = r.subject_id
                    WHERE r.kind = 'QUEST_VIDEO'
                      AND r.status IN ('APPROVED', 'REJECTED')
                      AND r.decided_at < :settled
                      AND s.status = 'PENDING'
                    UNION ALL
                    SELECT 'leaderboard video ' || s.id || ' waits and is not in the review queue'
                    FROM record_submission s
                    WHERE s.status = 'PENDING'
                      AND s.created_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM review r WHERE r.kind = 'RECORD_VIDEO' AND r.subject_id = s.id)
                    UNION ALL
                    SELECT 'the decision on leaderboard video ' || r.subject_id || ' never reached records'
                    FROM review r
                    JOIN record_submission s ON s.id = r.subject_id
                    WHERE r.kind = 'RECORD_VIDEO'
                      AND r.status IN ('APPROVED', 'REJECTED')
                      AND r.decided_at < :settled
                      AND s.status = 'PENDING'
                    UNION ALL
                    SELECT 'report ' || s.id || ' is open and not in the review queue'
                    FROM social_report s
                    WHERE s.status = 'OPEN'
                      AND s.created_at < :settled
                      AND NOT EXISTS (SELECT 1 FROM review r
                                      WHERE r.kind = 'REPORT' AND r.subject_id IN (s.subject_id, s.id))
                    UNION ALL
                    SELECT 'the decision on report ' || s.id || ' never reached social'
                    FROM review r
                    JOIN social_report s ON r.subject_id IN (s.subject_id, s.id)
                    WHERE r.kind = 'REPORT'
                      AND r.status IN ('APPROVED', 'REJECTED')
                      AND r.decided_at < :settled
                      AND s.status = 'OPEN'
                      AND s.created_at < r.decided_at
                    """),
            new DataCheck(
                    "leaderboard-places-rest-on-workouts",
                    "Every accepted leaderboard video belongs to a workout records know.",
                    """
                    SELECT 'accepted video ' || s.id || ' on board ' || s.board_id || ' names workout ' || s.workout_id
                               || ', which records do not know' AS ref
                    FROM record_submission s
                    WHERE s.status = 'APPROVED'
                      AND NOT EXISTS (SELECT 1 FROM record_workout r WHERE r.id = s.workout_id)
                    """),
            new DataCheck(
                    "erased-accounts-forgotten",
                    "No module keeps rows of an account that no longer exists.",
                    ACCOUNT_COLUMNS.stream().map(DataChecks::leftOf).collect(Collectors.joining("UNION ALL\n"))),
            new DataCheck(
                    "videos-move-on",
                    "No uploaded video waits long for its check, and none is kept past its time.",
                    """
                    SELECT 'video ' || v.id || ' has waited for its check since '
                               || to_char(v.uploaded_at AT TIME ZONE 'UTC', 'YYYY-MM-DD HH24:MI') || ' UTC' AS ref
                    FROM video v
                    WHERE v.status IN ('UPLOADED', 'CHECKING') AND v.uploaded_at < :settled
                    UNION ALL
                    SELECT 'video ' || v.id || ' should have been removed by '
                               || to_char(v.delete_after AT TIME ZONE 'UTC', 'YYYY-MM-DD HH24:MI') || ' UTC'
                    FROM video v
                    WHERE v.delete_after < :overdue
                    """),
            new DataCheck(
                    "push-receipts-asked",
                    "The push service was asked what became of every push within a day.",
                    """
                    SELECT 'push ' || t.id || ' to phone ' || t.device_id || ', sent '
                               || to_char(t.sent_at AT TIME ZONE 'UTC', 'YYYY-MM-DD HH24:MI') || ' UTC' AS ref
                    FROM push_ticket t
                    WHERE t.sent_at < :dayAgo
                    """),
            new DataCheck(
                    "weekly-reports-written",
                    "No weekly report has waited long to be written.",
                    """
                    SELECT 'the report of player ' || r.user_id || ' of the week of ' || r.week || ' has been due since '
                               || to_char(r.due_at AT TIME ZONE 'UTC', 'YYYY-MM-DD HH24:MI') || ' UTC' AS ref
                    FROM weekly_report r
                    WHERE r.due_at < :settled
                    """));

    public static List<DataCheck> all() {
        return ALL;
    }

    /** The columns that say whose a row is, as {@code table.column}. */
    public static List<String> accountColumns() {
        return ACCOUNT_COLUMNS;
    }

    /** The moment a migration ran in this database, which is when its module began to listen here. */
    private static String since(String migration) {
        return "(SELECT min(installed_on) FROM flyway_schema_history WHERE version = '" + migration + "')";
    }

    /** The rows a table still holds of accounts that are gone, one line per account. */
    private static String leftOf(String tableAndColumn) {
        String table = tableAndColumn.substring(0, tableAndColumn.indexOf('.'));
        String column = tableAndColumn.substring(tableAndColumn.indexOf('.') + 1);
        return """
                SELECT 'account %2$s is gone and %1$s still has ' || count(*) || ' of its rows (%3$s)' AS ref
                FROM %1$s t
                WHERE t.%3$s IS NOT NULL AND NOT EXISTS (SELECT 1 FROM app_user u WHERE u.id = t.%3$s)
                GROUP BY t.%3$s
                """
                .formatted(table, "' || t." + column + " || '", column);
    }
}
