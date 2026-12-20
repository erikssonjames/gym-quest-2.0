package com.heroweight.usertest;

import static com.heroweight.usertest.Stage.ok;

import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.usertest.Stage.SetOf;
import com.heroweight.usertest.Training.Session;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** One prepared player, and what they can do: every method is a request the app makes. */
final class Player {

    private final Stage stage;
    final String name;

    /** What the player is there for, in a few words. */
    final String purpose;

    SignedIn session;

    /** The workouts they finished, the first one first. */
    final List<String> workouts = new ArrayList<>();

    /** The videos they handed in, by the quest or the board: what the review queue calls the subject. */
    final Map<String, String> submissions = new HashMap<>();

    Player(Stage stage, String name, String purpose) {
        this.stage = stage;
        this.name = name;
        this.purpose = purpose;
    }

    String email() {
        return name + "@quest.test";
    }

    String id() {
        return session.userId();
    }

    /** Makes the account, the way the sign-up screen does, and picks the username. */
    void signUp() {
        signUpWithoutAName();
        patch("/api/v1/me", Map.of("username", name, "timeZone", stage.zone.getId()));
    }

    void signUpWithoutAName() {
        session = stage.api.register(email());
    }

    /** A new sign-in, for a token that knows what has changed about the account. */
    void signInAgain() {
        session = stage.api.login(email(), TestApi.PASSWORD);
    }

    String train(Session done) {
        return train(done.name(), done.sets());
    }

    String train(String title, List<SetOf> sets) {
        String id = stage.train(session, title, sets);
        workouts.add(id);
        return id;
    }

    String trainFast(String title, int secondsApart, List<SetOf> sets) {
        String id = stage.train(session, title, secondsApart, sets);
        workouts.add(id);
        return id;
    }

    /** Claims every quest that waits to be claimed, and the ones that turn up because of it. */
    void claimAll() {
        boolean claimed = true;
        while (claimed) {
            claimed = false;
            for (JsonNode quest : claimable()) {
                String period = quest.has("period") ? "?period=" + quest.get("period").asString() : "";
                put("/api/v1/quests/" + quest.get("id").asString() + "/claim" + period, null);
                claimed = true;
            }
        }
    }

    List<JsonNode> claimable() {
        JsonNode board = get("/api/v1/quests");
        List<JsonNode> ready = new ArrayList<>();
        for (JsonNode list : List.of(
                board.get("today").get("quests"),
                board.get("week").get("quests"),
                board.get("earlier"),
                board.get("journey").get("quests"),
                board.get("skill"))) {
            for (JsonNode quest : list) {
                if (quest.get("state").asString().equals("CLAIMABLE")) {
                    ready.add(quest);
                }
            }
        }
        return ready;
    }

    void handInForQuest(String questId) {
        String submission = Stage.newId();
        put("/api/v1/quests/" + questId + "/submissions/" + submission, Map.of("videoId", stage.upload(session)));
        submissions.put(questId, submission);
    }

    void handInForBoard(String boardId, String workoutId) {
        String submission = Stage.newId();
        put(
                "/api/v1/leaderboards/" + boardId + "/submissions/" + submission,
                Map.of("workoutId", workoutId, "videoId", stage.upload(session)));
        submissions.put(boardId, submission);
    }

    /** Puts one of their workouts on the feed and returns the post's id. */
    String share(String workoutId) {
        return put("/api/v1/feed/workouts/" + workoutId, null).get("postId").asString();
    }

    void comment(String postId, String text) {
        put("/api/v1/feed/posts/" + postId + "/comments/" + Stage.newId(), Map.of("text", text));
    }

    void react(String postId, String kind) {
        put("/api/v1/feed/posts/" + postId + "/reaction", Map.of("kind", kind));
    }

    void follow(Player other) {
        put("/api/v1/players/" + other.id() + "/follow", null);
    }

    void acceptFollower(Player other) {
        put("/api/v1/social/follow-requests/" + other.id(), null);
    }

    void goPrivate() {
        put("/api/v1/social/settings", Map.of("privateAccount", true));
    }

    void report(String subject, String subjectId, String reason, String note) {
        put(
                "/api/v1/social/reports/" + Stage.newId(),
                Map.of("subject", subject, "subjectId", subjectId, "reason", reason, "note", note));
    }

    void competeInWomen() {
        put("/api/v1/leaderboards/division", Map.of("division", "WOMEN"));
    }

    void tellBodyweight(double kg) {
        put("/api/v1/me/bodyweight", Map.of("kg", kg, "consent", true));
    }

    void appeal(String kind, String text) {
        for (JsonNode sanction : get("/api/v1/sanctions")) {
            if (sanction.get("kind").asString().equals(kind) && !sanction.has("appeal")) {
                put("/api/v1/sanctions/" + sanction.get("id").asString() + "/appeal", Map.of("text", text));
                return;
            }
        }
        throw new AssertionError(name + " has nothing of the kind to appeal against: " + kind);
    }

    /** As an admin: decides the review about this subject. */
    void decide(String subjectId, boolean approved, String note) {
        for (JsonNode review : get("/api/v1/admin/reviews")) {
            if (review.get("subjectId").asString().equals(subjectId)) {
                Map<String, Object> decision = new HashMap<>(Map.of("approved", approved));
                if (note != null) {
                    decision.put("note", note);
                }
                put("/api/v1/admin/reviews/" + review.get("id").asString() + "/decision", decision);
                return;
            }
        }
        throw new AssertionError("no review waits about " + subjectId);
    }

    /** As an admin: sanctions a player. {@code workoutId} is the workout whose XP is taken back, or null. */
    void sanction(Player other, String kind, String workoutId, String reason) {
        Map<String, Object> sanction = new HashMap<>(Map.of("userId", other.id(), "kind", kind, "reason", reason));
        if (workoutId != null) {
            sanction.put("workoutId", workoutId);
        }
        put("/api/v1/admin/sanctions/" + Stage.newId(), sanction);
    }

    /** As an admin: gives a player the middle tier of HeroWeight Plus until then. */
    void givePlus(Player other, Instant until) {
        put("/api/v1/admin/memberships/" + other.id(), Map.of("tier", "PLUS", "until", until.toString()));
    }

    /** Agrees to asking the AI and has a workout built. */
    void buildWithAi() {
        put("/api/v1/coach/consent", Map.of());
        String draft = "/api/v1/coach/drafts/" + Stage.newId();
        put(draft, Map.of("goal", "GENERAL", "minutes", 45));
        Instant deadline = Instant.now().plusSeconds(10);
        while (get(draft).get("status").asString().equals("WORKING")) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError(name + " still waits for a workout from AI");
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }

    long totalXp() {
        return get("/api/v1/progression").get("totalXp").asLong();
    }

    int level() {
        return get("/api/v1/progression").get("level").asInt();
    }

    JsonNode badge(String id) {
        for (JsonNode badge : get("/api/v1/badges")) {
            if (badge.get("id").asString().equals(id)) {
                return badge;
            }
        }
        throw new AssertionError("no badge " + id);
    }

    JsonNode skillQuest(String id) {
        for (JsonNode quest : get("/api/v1/quests").get("skill")) {
            if (quest.get("id").asString().equals(id)) {
                return quest;
            }
        }
        throw new AssertionError(name + " sees no skill quest " + id);
    }

    JsonNode get(String path) {
        return ok(stage.api.get(path, session.accessToken())).body();
    }

    JsonNode put(String path, Map<String, ?> body) {
        return ok(stage.api.put(path, body, session.accessToken())).body();
    }

    JsonNode post(String path, Map<String, ?> body) {
        return ok(stage.api.post(path, body, session.accessToken())).body();
    }

    void patch(String path, Map<String, ?> body) {
        ok(stage.api.patch(path, body, session.accessToken()));
    }

    Reply delete(String path) {
        return ok(stage.api.delete(path, session.accessToken()));
    }
}
