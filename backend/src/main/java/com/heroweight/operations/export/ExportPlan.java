package com.heroweight.operations.export;

import java.util.List;
import java.util.Map;

/**
 * What the export of a player's data is made of: one part per kind of thing HeroWeight keeps about
 * an account, each a query for the rows of that account.
 *
 * <p>A part hands out whole rows, so a column added to a table later is in the export without
 * anybody remembering it. What a part leaves out is named, and is one of three things: a secret
 * (the hash of a password or of a token), the service's own bookkeeping, or the id of another
 * person who acted as a reviewer.
 *
 * <p>Every column that says whose a row is has to be either covered by a part or listed in {@link
 * #NOT_EXPORTED} with the reason. {@code DataExportTests} finds those columns in the schema and
 * fails for one that is neither, so a new table cannot be forgotten here. The list it starts from
 * is the one the health check for erased accounts uses ({@code DataChecks.accountColumns()}), plus
 * identity's own tables, which point at the account with a foreign key.
 */
final class ExportPlan {

    private ExportPlan() {}

    /**
     * @param name what the part is called in the export
     * @param covers the columns, as {@code table.column}, whose rows this part hands out
     * @param sql a query with one column, {@code row}, of JSON objects, for the account {@code :user}
     */
    record Part(String name, List<String> covers, String sql) {}

    static final List<Part> PARTS = List.of(
            rows("account", "app_user", "id", "t.id", "password_hash", "failed_logins", "locked_until", "version"),
            new Part(
                    "profilePicture",
                    List.of("profile_picture.user_id"),
                    // The picture itself as base64, which a program can turn back into the JPEG.
                    """
                    SELECT (to_jsonb(t) - 'image')
                               || jsonb_build_object('jpegBase64', translate(encode(t.image, 'base64'), chr(10), '')) AS row
                    FROM profile_picture t
                    WHERE t.user_id = :user
                    """),
            rows("roles", "user_role", "user_id", "t.role"),
            rows("signInProviders", "social_login", "user_id", "t.created_at"),
            rows(
                    "devices",
                    "auth_session",
                    "user_id",
                    "t.created_at",
                    "refresh_token_hash",
                    "previous_refresh_token_hash"),
            rows("emailCodes", "email_code", "user_id", "t.created_at", "code_hash"),
            new Part(
                    "plans",
                    List.of("workout_plan.user_id"),
                    """
                    SELECT to_jsonb(t) || jsonb_build_object('exercises', (
                               SELECT coalesce(jsonb_agg((to_jsonb(e) - 'plan_id') || jsonb_build_object('exercise', x.name)
                                                         ORDER BY e.position), '[]'::jsonb)
                               FROM workout_plan_exercise e
                               JOIN exercise x ON x.id = e.exercise_id
                               WHERE e.plan_id = t.id)) AS row
                    FROM workout_plan t
                    WHERE t.user_id = :user
                    ORDER BY t.created_at, t.id
                    """),
            new Part(
                    "workouts",
                    List.of("workout.user_id"),
                    """
                    SELECT to_jsonb(t) || jsonb_build_object('sets', (
                               SELECT coalesce(jsonb_agg((to_jsonb(s) - 'workout_id') || jsonb_build_object('exercise', x.name)
                                                         ORDER BY s.position), '[]'::jsonb)
                               FROM workout_set s
                               JOIN exercise x ON x.id = s.exercise_id
                               WHERE s.workout_id = t.id)) AS row
                    FROM workout t
                    WHERE t.user_id = :user
                    ORDER BY t.started_at, t.id
                    """),
            rows("xp", "xp_event", "user_id", "t.created_at, t.id"),
            rows("xpTotal", "player_progress", "user_id", "t.user_id"),
            rows("xpBySkill", "skill_progress", "user_id", "t.skill"),
            rows("workoutAssessments", "workout_assessment", "user_id", "t.occurred_at, t.id", "reviewed_by"),
            rows("workoutFlags", "integrity_flag", "user_id", "t.created_at, t.id"),
            rows("exerciseBaselines", "exercise_record", "user_id", "t.occurred_at, t.id"),
            rows("reviews", "review", "user_id", "t.opened_at, t.id", "decided_by"),
            rows("sanctions", "sanction", "user_id", "t.imposed_at, t.id", "imposed_by", "lifted_by"),
            rows(
                    "videos",
                    "video",
                    "user_id",
                    "t.created_at, t.id",
                    "upload_id",
                    "part_size",
                    "check_attempts",
                    "check_started_at"),
            rows("questWorkouts", "quest_activity", "user_id", "t.occurred_at, t.id"),
            rows("questClaims", "quest_claim", "user_id", "t.claimed_at, t.id"),
            rows("questVideos", "quest_submission", "user_id", "t.created_at, t.id"),
            rows("badges", "badge_award", "user_id", "t.awarded_at, t.id"),
            rows("recordWorkouts", "record_workout", "user_id", "t.occurred_at, t.id"),
            rows("leaderboardVideos", "record_submission", "user_id", "t.created_at, t.id"),
            rows("leaderboardDivision", "record_player", "id", "t.id"),
            rows("privacy", "social_player", "id", "t.id"),
            rows("following", "social_follow", "follower_id", "t.created_at, t.id"),
            rows("followers", "social_follow", "followee_id", "t.created_at, t.id"),
            rows("blocked", "social_block", "blocker_id", "t.created_at, t.id"),
            rows("posts", "feed_post", "user_id", "t.created_at, t.id"),
            rows("postsWithheld", "feed_withheld", "user_id", "t.created_at"),
            rows("reactions", "feed_reaction", "user_id", "t.created_at, t.id"),
            rows("comments", "feed_comment", "user_id", "t.created_at, t.id"),
            rows("reportsMade", "social_report", "reporter_id", "t.created_at, t.id"),
            rows("notifications", "notification", "user_id", "t.created_at, t.id"),
            rows("notificationSettings", "notification_settings", "id", "t.id"),
            rows("pushDevices", "push_device", "user_id", "t.created_at, t.id"),
            rows("membership", "membership", "id", "t.id", "granted_by"),
            rows("aiConsent", "coach_consent", "id", "t.id"),
            rows("aiWorkouts", "coach_draft", "user_id", "t.created_at, t.id"),
            rows("weeklyReports", "weekly_report", "user_id", "t.week"));

    /**
     * The columns that name an account and are in no part, each with why: the row is about what
     * somebody else did, and handing it out would tell on that person.
     */
    static final Map<String, String> NOT_EXPORTED = Map.of(
            "social_block.blocked_id",
            "Who has blocked the player. A blocked player is not told, and the export does not tell either.",
            "social_report.reported_user_id",
            "What other players reported about the player. It would name who reported. What came of a report "
                    + "is in the player's reviews and sanctions, which are exported.",
            "notification.actor_id",
            "A line in another player's list of notifications, about something this player did. The thing "
                    + "itself (the follow, the reaction, the comment) is exported.");

    /** The rows of one table that belong to the account, whole but for the columns named. */
    private static Part rows(String name, String table, String column, String order, String... hidden) {
        StringBuilder row = new StringBuilder("to_jsonb(t)");
        for (String hide : hidden) {
            row.append(" - '").append(hide).append('\'');
        }
        return new Part(
                name,
                List.of(table + "." + column),
                "SELECT %s AS row FROM %s t WHERE t.%s = :user ORDER BY %s".formatted(row, table, column, order));
    }
}
