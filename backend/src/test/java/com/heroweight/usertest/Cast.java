package com.heroweight.usertest;

import static com.heroweight.usertest.Training.lift;
import static com.heroweight.usertest.Training.of;
import static com.heroweight.usertest.Training.ordinary;
import static com.heroweight.usertest.Training.reps;

import com.heroweight.progression.rules.DayLimit;
import com.heroweight.progression.rules.LevelCurve;
import com.heroweight.progression.rules.Rules;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import tools.jackson.databind.JsonNode;

/**
 * The prepared players of the user test: who they are, what they did before the sitting begins,
 * and what must be true of each when it does. {@code docs/user-test.md} walks through the app with
 * them.
 */
final class Cast {

    /** How long after midnight a sitting can be prepared: what some players did "today" takes a while. */
    static final Duration INTO_THE_DAY = Duration.ofHours(1);

    /** What is left to the next level or rank of the players who are just short of one: a few sets. */
    private static final int SHORT_BY_AT_LEAST = 260;

    private static final int SHORT_BY_AT_MOST = 360;

    private final Stage stage;
    private final LevelCurve levels;
    private final Rules rules;
    private final Map<String, Player> players = new LinkedHashMap<>();
    private final Map<String, Callable<Boolean>> promises = new LinkedHashMap<>();

    private final Player boss;

    Cast(Stage stage, Rules rules) {
        this.stage = stage;
        this.rules = rules;
        this.levels = new LevelCurve(rules.overallCurve());
        Duration intoUtcDay = Duration.between(
                stage.now.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC), stage.now);
        if (stage.now.isBefore(stage.on(stage.today, 0, 0).plus(INTO_THE_DAY)) || intoUtcDay.compareTo(INTO_THE_DAY) < 0) {
            throw new IllegalStateException("It is too soon after midnight, here or in UTC: some of the players have"
                    + " trained today already. Try again an hour into the day.");
        }
        if (stage.today.getDayOfWeek() == DayOfWeek.MONDAY && stage.now.isBefore(stage.on(stage.today, 8, 5))) {
            throw new IllegalStateException("It is too early on a Monday: the reports of last week are written at"
                    + " eight. Try again after that.");
        }
        boss = boss();
        crowd();
        veteran();
        popular();
        beginners();
        justShort();
        integrity();
        standing();
        videos();
        social();
        accounts();
        membership();
        plusShowcase();
        weeklyReports();
    }

    List<Player> players() {
        return List.copyOf(players.values());
    }

    /** What was promised and does not hold. Empty when every player is in the state they are for. */
    List<String> broken() {
        List<String> broken = new ArrayList<>();
        promises.forEach((promise, check) -> {
            try {
                if (!check.call()) {
                    broken.add(promise);
                }
            } catch (Exception | AssertionError e) {
                broken.add(promise + " (" + e + ")");
            }
        });
        return broken;
    }

    private Player player(String name, String purpose) {
        Player player = new Player(stage, name, purpose);
        players.put(name, player);
        return player;
    }

    private void promise(String what, Callable<Boolean> check) {
        if (promises.put(what, check) != null) {
            throw new IllegalArgumentException("promised twice: " + what);
        }
    }

    /** Has a player train their ordinary sessions, one every few days. */
    private void regular(Player player, double strength, int fromDaysAgo, int toDaysAgo, int everyDays) {
        int nth = 0;
        for (int day = fromDaysAgo; day >= toDaysAgo; day -= everyDays) {
            int session = nth++;
            stage.at(stage.daysAgo(day, 18, minuteOf(player)), () -> player.train(ordinary(session, strength)));
        }
    }

    /** Players do not all finish at the same minute. */
    private static int minuteOf(Player player) {
        return Math.floorMod(player.name.hashCode(), 50);
    }

    private Player boss() {
        Player admin = player("boss", "The admin. The review queue holds at least two of each kind.");
        stage.at(stage.daysAgo(170, 8, 0), admin::signUp);
        promise("boss is an admin and has two reviews of every kind to decide", () -> {
            Map<String, Integer> waiting = new LinkedHashMap<>();
            for (JsonNode review : admin.get("/api/v1/admin/reviews")) {
                waiting.merge(review.get("kind").asString(), 1, Integer::sum);
            }
            return waiting.size() == 5 && waiting.values().stream().allMatch(count -> count >= 2);
        });
        return admin;
    }

    /** Six players who fill the leaderboards and the feeds. They can be signed in to like any other. */
    private void crowd() {
        record Lifter(String name, double strength, double bench, double squat, boolean women) {}
        List<Lifter> lifters = List.of(
                new Lifter("nils", 1.3, 110, 150, false),
                new Lifter("oskar", 1.1, 95, 140, false),
                new Lifter("viktor", 1.5, 130, 180, false),
                new Lifter("freja", 0.8, 70, 110, true),
                new Lifter("maja", 0.7, 62.5, 100, true),
                new Lifter("elin", 0.9, 75, 120, true));
        for (Lifter lifter : lifters) {
            Player player = player(
                    lifter.name(), "On the bench press and squat boards in " + (lifter.women() ? "Women" : "Open") + ".");
            stage.at(stage.daysAgo(62, 9, minuteOf(player)), () -> {
                player.signUp();
                if (lifter.women()) {
                    player.competeInWomen();
                }
            });
            regular(player, lifter.strength(), 60, 2, 6);
            stage.at(stage.daysAgo(13, 19, 30), () -> {
                String best = player.train(
                        "Testing day",
                        of(
                                lift("bench-press", 2, 5, lifter.bench() * 0.8),
                                lift("bench-press", 1, 1, lifter.bench()),
                                lift("back-squat", 2, 5, lifter.squat() * 0.8),
                                lift("back-squat", 1, 1, lifter.squat())));
                player.handInForBoard("bench-press", best);
                player.handInForBoard("back-squat", best);
            });
            stage.at(stage.daysAgo(12, 9, minuteOf(player)), () -> {
                boss.decide(player.submissions.get("bench-press"), true, null);
                boss.decide(player.submissions.get("back-squat"), true, null);
            });
        }
        Player nils = players.get("nils");
        Player freja = players.get("freja");
        stage.at(stage.daysAgo(58, 12, 0), () -> {
            nils.follow(freja);
            freja.follow(nils);
        });
        promise("nils and freja follow each other", () -> {
            JsonNode page = nils.get("/api/v1/players/" + freja.id());
            return page.get("relation").asString().equals("FOLLOWING") && page.get("followsMe").asBoolean();
        });
        promise("both divisions of the bench press board list several players", () -> {
            for (String division : List.of("OPEN", "WOMEN")) {
                if (nils.get("/api/v1/leaderboards/bench-press?division=" + division).get("entries").size() < 3) {
                    return false;
                }
            }
            return true;
        });
    }

    /** Five months of training with everything claimed: levels, badges, records and a history to page through. */
    private void veteran() {
        Player veteran =
                player("veteran", "Five months of training: a long history, a streak, badges, records, two plans.");
        stage.at(stage.daysAgo(152, 9, 0), () -> {
            veteran.signUp();
            veteran.patch("/api/v1/me", Map.of("displayName", "Vera Andersson"));
            veteran.tellBodyweight(78.5);
        });
        regular(veteran, 1.2, 150, 2, 2);
        for (int day = 149; day > 2; day -= 7) {
            stage.at(stage.daysAgo(day, 12, 0), veteran::claimAll);
        }
        stage.at(stage.daysAgo(1, 12, 0), () -> {
            veteran.claimAll();
            for (String workout : veteran.workouts.subList(veteran.workouts.size() - 3, veteran.workouts.size())) {
                veteran.share(workout);
            }
            plan(veteran, "Push day", "bench-press", "overhead-press", "triceps-pushdown");
            plan(veteran, "Pull day", "deadlift", "barbell-row", "barbell-curl");
        });
        promise("veteran has more sessions than three pages of history hold", () -> veteran.workouts.size() > 60);
        promise(
                "veteran has a streak of at least twenty weeks",
                () -> veteran.get("/api/v1/quests").get("streakWeeks").asInt() >= 20);
        promise("veteran has two plans", () -> veteran.get("/api/v1/workout-plans").size() == 2);
        promise("veteran has gone through the journey", () -> {
            JsonNode journey = veteran.get("/api/v1/quests").get("journey");
            return journey.get("done").asInt() == journey.get("total").asInt();
        });
    }

    private void plan(Player player, String name, String... slugs) {
        List<Map<String, Object>> exercises = new ArrayList<>();
        for (String slug : slugs) {
            exercises.add(
                    Map.of("exerciseId", stage.exercise(player.session, slug), "targetSets", 3, "targetReps", 8));
        }
        player.put("/api/v1/workout-plans/" + Stage.newId(), Map.of("name", name, "exercises", exercises));
    }

    /** A public player with followers, whose last shared session has more comments than one page shows. */
    private void popular() {
        Player popular = player("popular", "Public, with followers and posts. One post has more than fifty comments.");
        List<Player> crowd = crowd("nils", "oskar", "viktor", "freja", "maja", "elin");
        stage.at(stage.daysAgo(40, 9, 0), popular::signUp);
        stage.at(stage.daysAgo(39, 9, 0), () -> crowd.forEach(one -> one.follow(popular)));
        regular(popular, 1.0, 38, 4, 3);
        stage.at(stage.daysAgo(3, 18, 0), () -> {
            String post = popular.share(popular.train("The long one", ordinary(0, 1.1).sets()));
            List<String> kinds = List.of("RESPECT", "FIRE", "STRONG");
            for (int i = 0; i < crowd.size(); i++) {
                crowd.get(i).react(post, kinds.get(i % kinds.size()));
            }
            List<String> words = List.of("Strong session!", "Respect.", "What is next week's plan?", "Nice and heavy.");
            for (int i = 0; i < 55; i++) {
                crowd.get(i % crowd.size()).comment(post, (i + 1) + ". " + words.get(i % words.size()));
            }
            popular.comment(post, "Thank you all!");
        });
        // Three reports for the queue: about a comment, a player and a post.
        stage.at(stage.daysAgo(1, 20, 0), () -> {
            String post = popular.share(popular.workouts.get(popular.workouts.size() - 2));
            Player oskar = players.get("oskar");
            oskar.comment(post, "Nobody believes these numbers, you clown.");
            JsonNode comment = popular.get("/api/v1/feed/posts/" + post + "/comments").get("comments").get(0);
            popular.report("COMMENT", comment.get("id").asString(), "HARASSMENT", "He does this every week.");
            players.get("maja").report("PLAYER", oskar.id(), "CHEATING", "The squat in the video is not to depth.");
            players.get("elin").report("POST", post, "SPAM", "The same session again and again.");
        });
        promise(
                "popular has six followers",
                () -> popular.get("/api/v1/players/" + popular.id()).get("followers").asInt() == 6);
        promise("popular has a post with more than fifty comments", () -> {
            for (JsonNode post : popular.get("/api/v1/players/" + popular.id() + "/posts").get("posts")) {
                if (post.get("comments").asInt() > 50) {
                    return true;
                }
            }
            return false;
        });
    }

    private List<Player> crowd(String... names) {
        List<Player> crowd = new ArrayList<>();
        for (String name : names) {
            crowd.add(players.get(name));
        }
        return crowd;
    }

    private void beginners() {
        Player rookie = player("rookie", "Has never trained.");
        stage.at(stage.daysAgo(1, 9, 0), rookie::signUp);
        promise(
                "rookie has never trained",
                () -> rookie.get("/api/v1/workouts").get("items").isEmpty());

        // The first of today's quests is one of three, and five sets of eight finish any of them.
        Player almost = player("almost", "One set of eight reps short of today's first quest.");
        stage.at(stage.daysAgo(3, 9, 0), almost::signUp);
        stage.at(stage.daysAgo(2, 18, 0), () -> almost.train("First session", reps("push-up", 4, 8)));
        stage.at(stage.minutesAgo(30), () -> {
            JsonNode quest = first(almost);
            int oneShort = quest.get("target").asInt() - 1;
            int sets =
                    switch (quest.get("metric").asString()) {
                        case "SETS" -> oneShort;
                        case "REPS" -> oneShort / 8;
                        // "Train today" is done by any session, so there is none yet.
                        default -> 0;
                    };
            if (sets > 0) {
                almost.train("A short one", reps("push-up", sets, 8));
            }
        });
        promise("almost is one set short of today's first quest", () -> {
            JsonNode quest = first(almost);
            int aSet = quest.get("metric").asString().equals("REPS") ? 8 : 1;
            return quest.get("state").asString().equals("OPEN")
                    && quest.get("target").asInt() - quest.get("progress").asInt() <= aSet;
        });

        Player claimant = player(
                "claimant", "Quests to claim: one of today, one of yesterday, and the first step of the journey.");
        stage.at(stage.daysAgo(3, 9, 0), claimant::signUp);
        stage.at(stage.daysAgo(1, 18, 0), () -> claimant.train("Yesterday", reps("push-up", 5, 8)));
        stage.at(stage.minutesAgo(25), () -> claimant.train("Today", reps("bodyweight-squat", 5, 8)));
        promise(
                "claimant has a quest of today to claim",
                () -> first(claimant).get("state").asString().equals("CLAIMABLE"));
        promise("claimant has a quest of yesterday to claim", () -> {
            for (JsonNode quest : claimant.get("/api/v1/quests").get("earlier")) {
                if (quest.get("kind").asString().equals("DAILY")
                        && quest.get("period").asString().equals(stage.today.minusDays(1).toString())) {
                    return true;
                }
            }
            return false;
        });
        promise("claimant has the first step of the journey to claim", () -> claimant.claimable().stream()
                .anyMatch(quest -> quest.get("id").asString().equals("journey-first-workout")));
    }

    private static JsonNode first(Player player) {
        return player.get("/api/v1/quests").get("today").get("quests").get(0);
    }

    /** Players one ordinary workout away from something. */
    private void justShort() {
        int level = 8;
        Player levelup = player("levelup", "A few sets short of level " + level + ".");
        stage.at(stage.daysAgo(13, 9, 0), levelup::signUp);
        trainUpTo(levelup, level, 12, 2);
        promise("levelup is just short of a level", () -> isShort(levelup, level));

        Rules.Rank rank = rules.ranks().get(2);
        Player rankup = player("rankup", "A few sets short of the rank " + rank.name() + ".");
        stage.at(stage.daysAgo(15, 9, 0), rankup::signUp);
        // Within two weeks, so that no badge for a streak of four pays on top of the last sets.
        trainUpTo(rankup, rank.level(), 14, 1);
        promise("rankup is just short of a rank", () -> isShort(rankup, rank.level()));

        Player maxedout = player("maxedout", "Has reached today's limit on workout XP.");
        stage.at(stage.daysAgo(2, 9, 0), maxedout::signUp);
        for (int minutes : List.of(35, 10)) {
            stage.at(
                    stage.minutesAgo(minutes),
                    () -> maxedout.trainFast(
                            "As much as it takes",
                            40,
                            of(
                                    reps("push-up", 6, 10),
                                    reps("inverted-row", 6, 10),
                                    reps("bodyweight-squat", 6, 10),
                                    reps("crunch", 6, 10),
                                    reps("glute-bridge", 6, 10))));
        }
        promise("maxedout has been paid all a day pays", () -> {
            long paid = 0;
            for (JsonNode workout :
                    maxedout.get("/api/v1/progression/workouts?workoutId=" + String.join(",", maxedout.workouts))) {
                paid += workout.get("xp").asLong();
            }
            return paid == DayLimit.cap(rules.day());
        });

        Player streaker = player("streaker", "A streak of five weeks, and no session yet this week.");
        LocalDate monday = stage.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        stage.at(stage.on(monday.minusWeeks(5), 8, 0), streaker::signUp);
        for (int week = 0; week < 5; week++) {
            for (int session = 0; session < 2; session++) {
                int nth = week * 2 + session;
                LocalDate day = monday.minusWeeks(5L - week).plusDays(1 + 3L * session);
                stage.at(stage.on(day, 18, 10), () -> streaker.train(ordinary(nth, 0.9)));
            }
        }
        promise(
                "streaker has a streak of five weeks",
                () -> streaker.get("/api/v1/quests").get("streakWeeks").asInt() == 5);

        Player tiershort = player("tiershort", "One session short of the second tier of Frequent Lifter.");
        stage.at(stage.daysAgo(74, 9, 0), tiershort::signUp);
        regular(tiershort, 1.0, 72, 3, 3);
        promise("tiershort is one session short of a badge's tier", () -> {
            JsonNode badge = tiershort.badge("frequent-lifter");
            return badge.get("tier").asInt() == 1
                    && badge.get("target").asInt() - badge.get("progress").asInt() == 1;
        });
    }

    /** Has a player train until only a few sets are missing to a level, and then stop. */
    private void trainUpTo(Player player, int level, int fromDaysAgo, int everyDays) {
        for (int day = fromDaysAgo; day >= 1; day -= everyDays) {
            boolean even = (fromDaysAgo - day) / everyDays % 2 == 0;
            stage.at(stage.daysAgo(day, 18, minuteOf(player)), () -> {
                long missing = levels.xpFor(level) - player.totalXp();
                if (missing <= SHORT_BY_AT_MOST) {
                    return;
                }
                // A full set pays a hundred, and of one exercise the first six do.
                int sets = (int) Math.min(12, (missing - SHORT_BY_AT_LEAST) / 100);
                player.train(
                        "Circuit",
                        of(
                                reps(even ? "push-up" : "inverted-row", (sets + 1) / 2, 10),
                                reps(even ? "bodyweight-squat" : "crunch", sets / 2, 10)));
            });
        }
    }

    private boolean isShort(Player player, int level) {
        long missing = levels.xpFor(level) - player.totalXp();
        return missing > 0 && missing <= SHORT_BY_AT_MOST;
    }

    /** Players whose next heavy set, or last one, gets a workout held. */
    private void integrity() {
        Player heavy = player("heavy", "Benches 60 kg for 8 reps. 120 kg for 8 gets the session held.");
        stage.at(stage.daysAgo(20, 9, 0), heavy::signUp);
        benches(heavy, 19, 4, 3);
        promise(
                "heavy has a baseline on the bench press and nothing held",
                () -> heldXp(heavy) == 0 && heavy.workouts.size() >= 5);

        Player distrusted =
                player("distrusted", "Trust below 30: benching 85 kg for 8 is held, where others only get a note.");
        stage.at(stage.daysAgo(20, 9, 30), distrusted::signUp);
        benches(distrusted, 19, 10, 3);
        for (int day : List.of(8, 6)) {
            stage.at(
                    stage.daysAgo(day, 18, 0),
                    () -> distrusted.train("A very good day", lift("bench-press", 3, 8, 140)));
            stage.at(
                    stage.daysAgo(day - 1, 9, 0),
                    () -> boss.decide(distrusted.workouts.getLast(), false, "More than twice the week before."));
        }
        promise("distrusted has a trust score below 30", () -> {
            JsonNode record = boss.get("/api/v1/admin/integrity/players/" + distrusted.id());
            return record.get("trust").asInt() < 30;
        });

        Player waiting = player("waiting", "Two sessions whose XP is held and waits for a reviewer.");
        stage.at(stage.daysAgo(20, 10, 0), waiting::signUp);
        benches(waiting, 19, 4, 3);
        for (int day : List.of(2, 1)) {
            stage.at(
                    stage.daysAgo(day, 18, 0),
                    () -> waiting.train("Heavy bench", lift("bench-press", 3, 8, 130)));
        }
        promise("waiting has the XP of two sessions held", () -> heldXp(waiting) == 600);
    }

    private void benches(Player player, int fromDaysAgo, int toDaysAgo, int everyDays) {
        for (int day = fromDaysAgo; day >= toDaysAgo; day -= everyDays) {
            stage.at(
                    stage.daysAgo(day, 17, minuteOf(player)),
                    () -> player.train("Bench day", of(lift("bench-press", 4, 8, 60), reps("inverted-row", 3, 10))));
        }
    }

    private static long heldXp(Player player) {
        JsonNode held = player.get("/api/v1/progression").get("heldXp");
        return held == null ? 0 : held.asLong();
    }

    /** One player for each sanction, and for each state of an appeal. */
    private void standing() {
        Player reversed = sanctioned("reversed", "The XP of one session was taken back. No appeal yet.");
        stage.at(stage.daysAgo(3, 10, 0), () -> takeBack(reversed, 0));
        promise("reversed can appeal", () -> sanctions(reversed, "XP_REVERSAL", false) == 1);

        Player excluded =
                sanctioned("excluded", "Left out of leaderboards, after being on the deadlift board. No appeal yet.");
        stage.at(stage.daysAgo(6, 18, 0), () -> {
            String best = excluded.train("Deadlift single", lift("deadlift", 1, 1, 120));
            excluded.handInForBoard("deadlift", best);
        });
        stage.at(
                stage.daysAgo(5, 10, 0), () -> boss.decide(excluded.submissions.get("deadlift"), true, null));
        stage.at(
                stage.daysAgo(3, 10, 10),
                () -> boss.sanction(excluded, "LEADERBOARD_EXCLUSION", null, "The plates in the video were not real."));
        promise(
                "excluded is left out of leaderboards and can appeal",
                () -> excluded.get("/api/v1/leaderboards").get("leftOut").asBoolean()
                        && sanctions(excluded, "LEADERBOARD_EXCLUSION", false) == 1);

        Player banned = sanctioned("banned", "Banned. No appeal yet.");
        stage.at(stage.daysAgo(3, 10, 20), () -> {
            boss.sanction(banned, "BAN", null, "Insults in the comments, after two warnings.");
            banned.signInAgain();
        });
        promise(
                "banned is banned and can appeal",
                () -> banned.get("/api/v1/me").get("banned").asBoolean() && sanctions(banned, "BAN", false) == 1);

        Player spent = sanctioned("spent", "Banned, and the one appeal was turned down.");
        stage.at(stage.daysAgo(4, 10, 0), () -> {
            boss.sanction(spent, "BAN", null, "A second account to get around a sanction.");
            spent.signInAgain();
        });
        stage.at(stage.daysAgo(3, 12, 0), () -> spent.appeal("BAN", "It is my brother's account, not mine."));
        stage.at(
                stage.daysAgo(2, 9, 0),
                () -> boss.decide(
                        spent.get("/api/v1/sanctions").get(0).get("id").asString(),
                        false,
                        "Both accounts log the same sessions at the same minute."));
        promise("spent has used up the appeal", () -> {
            JsonNode appeal = spent.get("/api/v1/sanctions").get(0).get("appeal");
            return appeal.get("status").asString().equals("REFUSED");
        });

        Player pleading =
                sanctioned("pleading", "Two sessions lost their XP, and both appeals wait for an answer.");
        stage.at(stage.daysAgo(3, 10, 30), () -> {
            takeBack(pleading, 0);
            takeBack(pleading, 1);
        });
        stage.at(stage.daysAgo(2, 12, 0), () -> {
            pleading.appeal("XP_REVERSAL", "I had a spotter. Ask anybody at the gym.");
            pleading.appeal("XP_REVERSAL", "I logged it after the session, that is all.");
        });
        promise("pleading waits for two answers", () -> sanctions(pleading, "XP_REVERSAL", true) == 2);
    }

    private Player sanctioned(String name, String purpose) {
        Player player = player(name, purpose);
        stage.at(stage.daysAgo(15, 9, minuteOf(player)), player::signUp);
        regular(player, 0.9, 14, 7, 3);
        return player;
    }

    private void takeBack(Player player, int workout) {
        boss.sanction(
                player,
                "XP_REVERSAL",
                player.workouts.get(workout),
                "The sets of this session were copied from the one before.");
    }

    /** How many sanctions of a kind a player has in place, with an appeal or without one. */
    private static long sanctions(Player player, String kind, boolean appealed) {
        long found = 0;
        for (JsonNode sanction : player.get("/api/v1/sanctions")) {
            if (sanction.get("kind").asString().equals(kind)
                    && !sanction.has("liftedAt")
                    && sanction.has("appeal") == appealed) {
                found++;
            }
        }
        return found;
    }

    /** Players with something to film, something handed in, and something turned down. */
    private void videos() {
        Player benchstar = player(
                "benchstar",
                "A bench of 140 kg that would lead the Open board, with no video handed in. Body weight told.");
        stage.at(stage.daysAgo(30, 9, 0), () -> {
            benchstar.signUp();
            benchstar.tellBodyweight(84);
        });
        regular(benchstar, 1.8, 28, 4, 4);
        stage.at(
                stage.daysAgo(2, 18, 0),
                () -> benchstar.train("A single", of(lift("bench-press", 2, 5, 110), lift("bench-press", 1, 1, 140))));
        promise("benchstar has the best bench of all and is on no board", () -> {
            JsonNode board = benchstar.get("/api/v1/leaderboards/bench-press?division=OPEN");
            double best = board.get("board").get("personalBest").get("value").asDouble();
            return best > board.get("entries").get(0).get("value").asDouble()
                    && !board.get("board").has("submission");
        });

        Player filmer =
                player("filmer", "Four videos wait for a reviewer: two for skill quests and two for leaderboards.");
        stage.at(stage.daysAgo(25, 9, 30), filmer::signUp);
        regular(filmer, 1.0, 24, 3, 3);
        stage.at(stage.daysAgo(2, 18, 30), () -> {
            String best = filmer.train(
                    "Testing day", of(lift("bench-press", 1, 1, 80), lift("back-squat", 1, 1, 110)));
            filmer.handInForQuest("skill-pull-up-1");
            filmer.handInForQuest("skill-push-up-20");
            filmer.handInForBoard("bench-press", best);
            filmer.handInForBoard("back-squat", best);
        });
        promise(
                "filmer has two videos for skill quests waiting",
                () -> status(filmer, "skill-pull-up-1").equals("PENDING")
                        && status(filmer, "skill-push-up-20").equals("PENDING"));

        Player retaker =
                player("retaker", "Two videos were turned down: one for a skill quest and one for the squat board.");
        stage.at(stage.daysAgo(25, 10, 0), retaker::signUp);
        regular(retaker, 1.0, 24, 6, 3);
        stage.at(stage.daysAgo(5, 18, 0), () -> {
            String best = retaker.train("Testing day", lift("back-squat", 1, 1, 105));
            retaker.handInForQuest("skill-pull-up-1");
            retaker.handInForBoard("back-squat", best);
        });
        stage.at(stage.daysAgo(4, 9, 0), () -> {
            boss.decide(retaker.submissions.get("skill-pull-up-1"), false, "The chin stays below the bar.");
            boss.decide(retaker.submissions.get("back-squat"), false, "Not to depth. Film it from the side.");
        });
        promise(
                "retaker has a video for a skill quest turned down",
                () -> status(retaker, "skill-pull-up-1").equals("REJECTED"));
    }

    private static String status(Player player, String questId) {
        return player.skillQuest(questId).get("submission").get("status").asString();
    }

    private void social() {
        Player hermit = player("hermit", "A private account with one follower and two requests to answer.");
        Player notified = player("notified", "A private account with a notification of every kind, unread.");
        stage.at(stage.daysAgo(30, 11, 0), () -> {
            hermit.signUp();
            hermit.goPrivate();
            notified.signUp();
        });
        regular(hermit, 0.9, 28, 5, 6);
        benches(notified, 28, 8, 4);
        Player nils = players.get("nils");
        stage.at(stage.daysAgo(20, 12, 0), () -> nils.follow(notified));
        stage.at(stage.daysAgo(19, 12, 0), () -> notified.follow(hermit));
        stage.at(stage.daysAgo(18, 12, 0), () -> hermit.acceptFollower(notified));
        stage.at(stage.daysAgo(7, 20, 0), () -> {
            String post = notified.share(notified.workouts.getLast());
            nils.react(post, "FIRE");
            nils.comment(post, "Looking strong.");
        });
        stage.at(
                stage.daysAgo(6, 18, 0),
                () -> notified.train("Heavy bench", lift("bench-press", 3, 8, 130)));
        stage.at(
                stage.daysAgo(5, 9, 0),
                () -> boss.decide(notified.workouts.getLast(), true, "Seen on video. Well done."));
        stage.at(
                stage.daysAgo(4, 9, 0),
                () -> boss.sanction(
                        notified, "XP_REVERSAL", notified.workouts.get(0), "This session was logged twice."));
        stage.at(stage.daysAgo(3, 9, 0), notified::goPrivate);
        stage.at(stage.daysAgo(2, 12, 0), () -> {
            players.get("maja").follow(notified);
            players.get("elin").follow(hermit);
            players.get("viktor").follow(hermit);
        });
        promise("notified has an unread notification of every kind", () -> {
            List<String> kinds = new ArrayList<>();
            for (JsonNode one : notified.get("/api/v1/notifications").get("notifications")) {
                if (!one.get("read").asBoolean()) {
                    kinds.add(one.get("kind").asString());
                }
            }
            return kinds.containsAll(List.of(
                    "FOLLOW_REQUEST",
                    "NEW_FOLLOWER",
                    "FOLLOW_ACCEPTED",
                    "REACTION",
                    "COMMENT",
                    "BADGE",
                    "REVIEW",
                    "SANCTION"));
        });
        promise(
                "hermit has two requests to answer",
                () -> hermit.get("/api/v1/social/follow-requests").size() == 2);
    }

    /** Accounts in the states the first screens ask about. */
    private void accounts() {
        Player nameless = player("nameless", "Signed up and has not picked a username.");
        stage.at(stage.daysAgo(1, 9, 0), nameless::signUpWithoutAName);
        promise("nameless has no username", () -> !nameless.get("/api/v1/me").has("username"));

        Player unasked = player("unasked", "From before the age and the terms were asked about.");
        Player outdated = player("outdated", "Agreed to terms that have changed since.");
        for (Player player : List.of(unasked, outdated)) {
            stage.at(stage.daysAgo(40, 9, 0), player::signUp);
            regular(player, 0.8, 12, 3, 4);
        }
        // Nothing in the API makes an old account, so these two are made old by hand.
        stage.at(stage.daysAgo(2, 9, 0), () -> {
            stage.jdbc.update(
                    "update app_user set age_confirmed_at = null, terms_version = null, terms_accepted_at = null"
                            + " where id = ?::uuid",
                    unasked.id());
            stage.jdbc.update(
                    "update app_user set terms_version = '2026-01-01' where id = ?::uuid", outdated.id());
        });
        promise("unasked is asked about the age and the terms", () -> {
            JsonNode me = unasked.get("/api/v1/me");
            return !me.get("ageConfirmed").asBoolean() && !me.get("termsAccepted").asBoolean();
        });
        promise("outdated is asked about the terms only", () -> {
            JsonNode me = outdated.get("/api/v1/me");
            return me.get("ageConfirmed").asBoolean() && !me.get("termsAccepted").asBoolean();
        });

        Player leaving =
                player("leaving", "Asked for the account to be deleted three days ago. Signing in brings it back.");
        stage.at(stage.daysAgo(30, 9, 0), leaving::signUp);
        regular(leaving, 0.9, 28, 5, 5);
        stage.at(stage.daysAgo(3, 9, 0), () -> leaving.delete("/api/v1/me"));
        promise(
                "leaving is in its grace period",
                () -> stage.jdbc.queryForObject(
                        "select deletion_requested_at is not null and purge_after > now() from app_user where id = ?::uuid",
                        Boolean.class,
                        leaving.id()));
    }

    /** A Plus player to explore without changing the accounts used in the membership flows. */
    private void plusShowcase() {
        Player plus = player("plus", "A year of Plus with Inferno and Molten equipped.");
        stage.at(stage.daysAgo(42, 9, 0), plus::signUp);
        regular(plus, 0.9, 39, 3, 3);
        stage.at(stage.daysAgo(1, 12, 0), () -> {
            boss.givePlus(plus, stage.daysAgo(-365, 12, 0));
            plus.patch("/api/v1/me", Map.of("avatar", "inferno", "cardStyle", "molten"));
        });
        promise("plus has active Plus and both premium looks equipped", () -> {
            JsonNode membership = plus.get("/api/v1/me/membership");
            JsonNode face = plus.get("/api/v1/me").get("face");
            return membership.get("active").asBoolean()
                    && membership.get("tier").asString().equals("PLUS")
                    && face.get("avatar").asString().equals("inferno")
                    && face.get("cardStyle").asString().equals("molten");
        });
    }

    private void membership() {
        Player member = player("member", "Has HeroWeight Plus for another month, and four months of training to draw.");
        Player lapsed = player("lapsed", "Had HeroWeight Plus until the day before yesterday, and has used the free tries of the AI.");
        stage.at(stage.daysAgo(125, 9, 0), () -> {
            member.signUp();
            member.tellBodyweight(72);
        });
        regular(member, 0.9, 120, 3, 3);
        stage.at(stage.daysAgo(45, 9, 0), lapsed::signUp);
        regular(lapsed, 0.9, 40, 4, 4);
        stage.at(stage.daysAgo(32, 10, 0), () -> {
            boss.givePlus(member, stage.daysAgo(-30, 12, 0));
            boss.givePlus(lapsed, stage.daysAgo(2, 12, 0));
        });
        stage.at(stage.daysAgo(1, 10, 0), () -> {
            for (int i = 0; i < 3; i++) {
                lapsed.buildWithAi();
            }
        });
        promise("member has the middle tier of Plus", () -> {
            JsonNode plus = member.get("/api/v1/me/membership");
            return plus.get("active").asBoolean()
                    && plus.get("tier").asString().equals("PLUS")
                    && member.get("/api/v1/coach").get("triesLeft").asInt() == 15;
        });
        promise("member has a long history in an exercise that got heavier", () -> {
            JsonNode sessions = member.get("/api/v1/records/exercises/" + exerciseIn(member, "Bench Press") + "/history")
                    .get("sessions");
            return sessions.size() >= 10
                    && sessions.get(sessions.size() - 1).get("bests").get(0).get("value").asDouble()
                            > sessions.get(0).get("bests").get(0).get("value").asDouble();
        });
        promise("member has two months to compare, a muscle trained in both, and an exercise that stands still", () -> {
            String period = "?from=" + stage.today.minusDays(29) + "&to=" + stage.today;
            for (JsonNode muscle : member.get("/api/v1/records/analysis" + period).get("muscles")) {
                if (muscle.get("muscle").asString().equals("CHEST")
                        && (muscle.get("directSets").asInt() == 0
                                || muscle.get("directSetsBefore").asInt() == 0)) {
                    return false;
                }
            }
            JsonNode bench = member.get(
                    "/api/v1/records/exercises/" + exerciseIn(member, "Bench Press") + "/analysis" + period);
            JsonNode dip =
                    member.get("/api/v1/records/exercises/" + exerciseIn(member, "Dip") + "/analysis" + period);
            return bench.has("timesBodyweight") && !bench.has("plateau") && dip.has("plateau");
        });
        promise("veteran has sessions from before the charts that everybody has", () -> {
            Player veteran = players.get("veteran");
            JsonNode history = veteran.get(
                    "/api/v1/records/exercises/" + exerciseIn(veteran, "Bench Press") + "/history");
            return history.has("chartsFrom")
                    && !history.get("sessions").isEmpty()
                    && !history.get("earlier").isEmpty();
        });
        promise("lapsed had Plus and no longer has it", () -> {
            JsonNode plus = lapsed.get("/api/v1/me/membership");
            return !plus.get("active").asBoolean() && plus.has("until");
        });
        promise("lapsed has no free try of the AI left", () -> {
            JsonNode coach = lapsed.get("/api/v1/coach");
            return coach.get("available").asBoolean() && coach.get("triesLeft").asInt() == 0;
        });
    }

    /**
     * The reports of the weeks, written on every Monday morning as the service does, and the players the
     * script reads them with: a member, a player who had Plus, and one whose first week just ended.
     */
    private void weeklyReports() {
        LocalDate thisMonday = stage.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (int weeks = 26; weeks >= 0; weeks--) {
            var morning = stage.on(thisMonday.minusWeeks(weeks), 8, 5);
            if (!morning.isAfter(stage.now)) {
                stage.at(morning, stage::writeReports);
            }
        }
        // What changed a week after its Monday (a sanction, a deleted session) is written again a minute later.
        stage.at(stage.minutesAgo(1), stage::writeReports);

        Player starter = player("starter", "Trained for the first time last week, and once this week.");
        LocalDate lastMonday = thisMonday.minusWeeks(1);
        stage.at(stage.on(lastMonday, 9, 0), starter::signUp);
        for (int day : List.of(1, 3, 5)) {
            int session = day;
            stage.at(stage.on(lastMonday.plusDays(day), 18, minuteOf(starter)), () -> starter.train(
                    ordinary(session, 0.8)));
        }
        stage.at(stage.minutesAgo(30), () -> starter.train(ordinary(7, 0.8)));

        promise("starter has the report of a first week, and the next one on its way", () -> {
            JsonNode archive = starter.get("/api/v1/weekly-reports");
            JsonNode reports = archive.get("reports");
            return reports.size() == 1
                    && reports.get(0).get("sessions").asInt() == 3
                    && starter.get("/api/v1/weekly-reports/" + reports.get(0).get("id").asString())
                            .get("first")
                            .asBoolean()
                    && archive.get("coming").get("from").asString().equals(thisMonday.toString());
        });
        Player member = players.get("member");
        promise("member has a report of every week, the last of them next to the weeks before", () -> {
            JsonNode reports = member.get("/api/v1/weekly-reports").get("reports");
            JsonNode latest = member.get("/api/v1/weekly-reports/" + reports.get(0).get("id").asString());
            JsonNode insights = latest.get("insights");
            return reports.size() >= 15
                    && reports.get(0).get("from").asString().equals(lastMonday.toString())
                    && insights.get("comparisons").get(0).has("average")
                    && insights.get("weeks").size() == 8
                    && (!insights.get("improvements").isEmpty() || !insights.get("plateaus").isEmpty());
        });
        Player lapsed = players.get("lapsed");
        promise("lapsed has reports, and none of what they are compared with", () -> {
            JsonNode reports = lapsed.get("/api/v1/weekly-reports").get("reports");
            return reports.size() >= 4
                    && !lapsed.get("/api/v1/weekly-reports/" + reports.get(0).get("id").asString())
                            .has("insights");
        });
        Player rookie = players.get("rookie");
        promise("rookie has no report, and none on its way", () -> {
            JsonNode archive = rookie.get("/api/v1/weekly-reports");
            return archive.get("reports").isEmpty() && !archive.has("coming");
        });
    }

    /** The id of an exercise the player has a record in. */
    private static String exerciseIn(Player player, String name) {
        for (JsonNode exercise : player.get("/api/v1/records")) {
            if (exercise.get("exerciseName").asString().equals(name)) {
                return exercise.get("exerciseId").asString();
            }
        }
        throw new AssertionError("no record in " + name);
    }
}
