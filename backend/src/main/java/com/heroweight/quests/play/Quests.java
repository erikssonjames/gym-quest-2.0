package com.heroweight.quests.play;

import com.heroweight.identity.UserDirectory;
import com.heroweight.media.VideoEvidence;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardKind;
import com.heroweight.quests.RewardWithdrawn;
import com.heroweight.quests.catalog.Periods;
import com.heroweight.quests.catalog.Quest;
import com.heroweight.quests.catalog.QuestCatalog;
import com.heroweight.quests.catalog.QuestKind;
import com.heroweight.quests.catalog.Rotation;
import com.heroweight.quests.rules.QuestRules;
import com.heroweight.quests.rules.QuestRulesInForce;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The quests of a player: where each stands, claiming the reward of one that is done, and handing
 * in a video for one that has to be proven.
 *
 * <p>Progress is counted every time from the workouts that count; only what was paid is stored. A
 * quest is done when what it counts reaches its target, and its reward is paid when the player
 * claims it. A claim is withdrawn when a workout it counted on goes away and the quest is no
 * longer done without it.
 */
@Service
public class Quests {

    private static final Logger log = LoggerFactory.getLogger(Quests.class);

    /** Where a player stands in a quest. Never two at once. */
    public enum State {
        /** Still being worked on, or waiting for a reviewer. */
        OPEN,
        /** Done. The reward waits to be claimed. */
        CLAIMABLE,
        /** The reward was paid. */
        CLAIMED
    }

    /**
     * One quest as one player stands in it.
     *
     * @param period the day or the Monday it was drawn for, or null for a quest that is done once
     * @param progress how much of the target is done, never more than the target
     * @param submission for a skill quest, the last video the player handed in, or null
     */
    public record Standing(Quest quest, LocalDate period, long progress, State state, QuestSubmission submission) {}

    /** The quests of one day or one week. */
    public record Period(LocalDate start, Instant endsAt, List<Standing> quests) {}

    /**
     * Everything the player's quest screen shows.
     *
     * @param streakWeeks how many weeks in a row the player has trained, up to this one
     * @param earlier quests of days and weeks that are over, whose reward can still be claimed
     * @param journeyDone how many journey quests are claimed
     * @param journey the journey quests the player is on now
     * @param skill the skill quests the player can go for, and the ones they have done
     */
    public record Board(
            int streakWeeks,
            Period today,
            Period week,
            List<Standing> earlier,
            int journeyDone,
            int journeyTotal,
            List<Standing> journey,
            List<Standing> skill) {}

    private record ClaimKey(String questId, LocalDate period) {}

    /** What standings are worked out from, read once per request. */
    private record Player(
            UUID userId,
            ZoneId zone,
            LocalDate today,
            QuestRules rules,
            List<Done> done,
            Set<ClaimKey> claimed,
            Map<String, QuestSubmission> submissions) {

        boolean hasClaimed(String questId, LocalDate period) {
            return claimed.contains(new ClaimKey(questId, period));
        }

        /** Whether a period that is over still lets its quests be claimed today. */
        boolean canStillClaim(QuestKind kind, LocalDate period) {
            return today.isBefore(Periods.endOf(kind, period).plusDays(rules.claim().days()));
        }
    }

    private final QuestCatalog catalog;
    private final Rotation rotation;
    private final Activities activities;
    private final QuestClaimRepository claims;
    private final QuestSubmissionRepository submissions;
    private final QuestRulesInForce rules;
    private final UserDirectory users;
    private final VideoEvidence evidence;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Quests(
            QuestCatalog catalog,
            Rotation rotation,
            Activities activities,
            QuestClaimRepository claims,
            QuestSubmissionRepository submissions,
            QuestRulesInForce rules,
            UserDirectory users,
            VideoEvidence evidence,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.catalog = catalog;
        this.rotation = rotation;
        this.activities = activities;
        this.claims = claims;
        this.submissions = submissions;
        this.rules = rules;
        this.users = users;
        this.evidence = evidence;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** The player's quests as they stand right now, by the player's own calendar. */
    @Transactional(readOnly = true)
    public Board board(UUID userId) {
        Player player = player(userId);

        List<Standing> earlier = new ArrayList<>();
        for (QuestKind kind : List.of(QuestKind.DAILY, QuestKind.WEEKLY)) {
            LocalDate period = Periods.before(kind, Periods.startOf(kind, player.today()));
            for (; player.canStillClaim(kind, period); period = Periods.before(kind, period)) {
                if (Tally.within(player.done(), kind, period).isEmpty()) {
                    // Nothing was done in it, so nothing of it can be ready.
                    continue;
                }
                for (Quest quest : rotation.of(kind, period)) {
                    Standing standing = standing(player, quest, period);
                    if (standing.state() == State.CLAIMABLE) {
                        earlier.add(standing);
                    }
                }
            }
        }

        List<Quest> journey = catalog.questsOf(QuestKind.JOURNEY);
        return new Board(
                Streaks.current(
                        player.done().stream().map(Done::day).toList(),
                        player.rules().streak().daysPerWeek(),
                        player.today()),
                period(player, QuestKind.DAILY),
                period(player, QuestKind.WEEKLY),
                earlier,
                (int) journey.stream().filter(quest -> player.hasClaimed(quest.getId(), null)).count(),
                journey.size(),
                journey.stream()
                        .filter(quest -> unlocked(player, quest) && !player.hasClaimed(quest.getId(), null))
                        .map(quest -> standing(player, quest, null))
                        .toList(),
                catalog.questsOf(QuestKind.SKILL).stream()
                        .filter(quest -> unlocked(player, quest))
                        .map(quest -> standing(player, quest, null))
                        .toList());
    }

    /**
     * Collects the reward of a quest that is done. Claiming again changes nothing.
     *
     * @param period the day or the Monday the quest was drawn for; left out for a quest that is done once
     */
    @Transactional
    public Standing claim(UUID userId, String questId, LocalDate period) {
        // One change to a player's quests at a time.
        locks.lock(userId);
        Quest quest = catalog.quest(questId).orElseThrow(Quests::noSuchQuest);
        Player player = player(userId);
        if (quest.getKind().periodic()) {
            if (period == null
                    || period.isAfter(player.today())
                    || !Periods.isStart(quest.getKind(), period)
                    || !rotation.has(quest.getKind(), period, questId)) {
                throw noSuchQuest();
            }
        } else if (period != null) {
            throw noSuchQuest();
        }

        Standing standing = standing(player, quest, period);
        if (standing.state() == State.CLAIMED) {
            return standing;
        }
        if (quest.getKind().periodic() && !player.canStillClaim(quest.getKind(), period)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "claim_expired", "It is too late to claim the reward of this quest.");
        }
        if (!unlocked(player, quest)) {
            throw locked();
        }
        if (standing.state() != State.CLAIMABLE) {
            throw new ApiException(HttpStatus.CONFLICT, "quest_not_done", "This quest is not done yet.");
        }

        Instant now = clock.instant();
        QuestClaim claim = claims.save(new QuestClaim(Ids.newId(), userId, questId, period, quest.getXp(), now));
        publisher.publishEvent(new RewardEarned(
                claim.getId(),
                RewardKind.QUEST,
                userId,
                quest.getTitle(),
                quest.getXp(),
                quest.getRewardSkill(),
                now,
                !quest.getKind().periodic()));
        log.atInfo()
                .addKeyValue("questId", questId)
                .addKeyValue("period", period)
                .addKeyValue("xp", quest.getXp())
                .log("quest claimed");
        return new Standing(quest, period, standing.progress(), State.CLAIMED, standing.submission());
    }

    /**
     * Hands in a video as proof of a skill quest. It goes to the review queue; the quest can be
     * claimed once a reviewer has accepted it. The phone names the submission, so handing in the
     * same one again changes nothing.
     */
    @Transactional
    public Standing submit(UUID userId, String questId, UUID submissionId, UUID videoId) {
        locks.lock(submissionId);
        Optional<QuestSubmission> known = submissions.findById(submissionId);
        if (known.isPresent()) {
            QuestSubmission sent = known.get();
            if (!sent.getUserId().equals(userId) || !sent.getQuestId().equals(questId) || !sent.getVideoId().equals(videoId)) {
                throw new ApiException(
                        HttpStatus.CONFLICT, "submission_mismatch", "That is not what was handed in under this id.");
            }
            return standing(player(userId), catalog.quest(questId).orElseThrow(Quests::noSuchQuest), null);
        }

        Instant now = clock.instant();
        Quest quest = catalog.quest(questId)
                .filter(found -> found.getKind() == QuestKind.SKILL && found.isActive(now))
                .orElseThrow(Quests::noSuchQuest);
        // One video of a player at a time, so that the checks below hold.
        locks.lock(userId);
        Player player = player(userId);
        if (!unlocked(player, quest)) {
            throw locked();
        }
        QuestSubmission last = player.submissions().get(questId);
        if (last != null && last.getStatus() == SubmissionStatus.APPROVED) {
            throw new ApiException(HttpStatus.CONFLICT, "quest_done", "This quest is already done.");
        }
        if (last != null && last.getStatus() == SubmissionStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "already_submitted", "A video for this quest is already waiting for a reviewer.");
        }
        if (submissions.existsByVideoId(videoId) || !evidence.canBeHandedIn(videoId, userId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "video_not_ready", "That video cannot be handed in. Upload it again.");
        }

        QuestSubmission submission = submissions.save(new QuestSubmission(submissionId, userId, questId, videoId, now));
        List<String> notes = new ArrayList<>();
        notes.add("It has to show: " + quest.getDetail());
        notes.add("Accepting it lets the player claim %s XP.".formatted(String.format(Locale.ENGLISH, "%,d", quest.getXp())));
        if (last != null) {
            notes.add("An earlier video of the player for this quest was turned down.");
        }
        publisher.publishEvent(new ReviewRequested(
                ReviewKind.QUEST_VIDEO,
                submissionId,
                userId,
                now,
                "A video for the skill quest \"%s\".".formatted(quest.getTitle()),
                notes,
                videoId));
        log.atInfo()
                .addKeyValue("questId", questId)
                .addKeyValue("submissionId", submissionId)
                .addKeyValue("videoId", videoId)
                .log("quest video handed in");
        return new Standing(quest, null, 0, State.OPEN, submission);
    }

    /** A reviewer decided about a video. Accepted, its quest can be claimed; turned down, another can be handed in. */
    @Transactional
    public void decide(UUID userId, UUID submissionId, boolean approved, String note) {
        locks.lock(userId);
        submissions
                .findById(submissionId)
                .filter(submission -> submission.getStatus() == SubmissionStatus.PENDING)
                .ifPresent(submission -> {
                    submission.decide(approved, note == null || note.isBlank() ? null : note.strip(), clock.instant());
                    log.atInfo()
                            .addKeyValue("questId", submission.getQuestId())
                            .addKeyValue("submissionId", submissionId)
                            .addKeyValue("approved", approved)
                            .log("quest video decided");
                });
    }

    /**
     * Takes back the rewards of quests that are no longer done, after a workout stopped counting.
     * Only quests that counted the workout can be affected: the ones of its day and its week, and
     * the ones that count everything.
     *
     * @param done the workouts that count now
     * @param day the day that lost a workout
     */
    @Transactional
    public void withdrawUnmet(UUID userId, List<Done> done, LocalDate day) {
        int daysPerWeek = rules.get().streak().daysPerWeek();
        Instant now = clock.instant();
        for (QuestClaim claim : claims.findByUserIdAndWithdrawnAtIsNull(userId)) {
            Quest quest = catalog.quest(claim.getQuestId()).orElse(null);
            if (quest == null || quest.getKind() == QuestKind.SKILL) {
                // A skill quest was proven with a video, not counted from workouts.
                continue;
            }
            if (quest.getKind().periodic() && !Periods.startOf(quest.getKind(), day).equals(claim.getPeriodStart())) {
                continue;
            }
            if (counted(quest, claim.getPeriodStart(), done, daysPerWeek) >= quest.getTarget()) {
                continue;
            }
            claim.withdraw(now);
            publisher.publishEvent(new RewardWithdrawn(claim.getId(), RewardKind.QUEST, userId));
            log.atInfo()
                    .addKeyValue("questId", quest.getId())
                    .addKeyValue("period", claim.getPeriodStart())
                    .log("quest claim withdrawn");
        }
    }

    /** Removes everything quests hold of a user's claims and videos, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        submissions.deleteByUserId(userId);
        claims.deleteByUserId(userId);
    }

    private Player player(UUID userId) {
        ZoneId zone = users.timeZoneOf(userId);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        QuestRules current = rules.get();
        // Claims of days and weeks that can no longer be claimed are not needed to say where anything stands.
        LocalDate from = today.minusDays(14L + current.claim().days());
        Map<String, QuestSubmission> lastSubmission = new HashMap<>();
        submissions.findByUserIdOrderByCreatedAtAscIdAsc(userId)
                .forEach(submission -> lastSubmission.put(submission.getQuestId(), submission));
        return new Player(
                userId,
                zone,
                today,
                current,
                activities.counting(userId),
                claims.findStanding(userId, from).stream()
                        .map(claim -> new ClaimKey(claim.getQuestId(), claim.getPeriodStart()))
                        .collect(Collectors.toSet()),
                lastSubmission);
    }

    private Period period(Player player, QuestKind kind) {
        LocalDate start = Periods.startOf(kind, player.today());
        return new Period(
                start,
                Periods.endOf(kind, start).atStartOfDay(player.zone()).toInstant(),
                rotation.of(kind, start).stream()
                        .map(quest -> standing(player, quest, start))
                        .toList());
    }

    private Standing standing(Player player, Quest quest, LocalDate period) {
        QuestSubmission submission =
                quest.getKind() == QuestKind.SKILL ? player.submissions().get(quest.getId()) : null;
        long progress = quest.getKind() == QuestKind.SKILL
                ? (submission != null && submission.getStatus() == SubmissionStatus.APPROVED ? 1 : 0)
                : counted(quest, period, player.done(), player.rules().streak().daysPerWeek());
        State state = player.hasClaimed(quest.getId(), period)
                ? State.CLAIMED
                : progress >= quest.getTarget() ? State.CLAIMABLE : State.OPEN;
        return new Standing(quest, period, Math.min(progress, quest.getTarget()), state, submission);
    }

    /** How much of what a quest counts was done, in the quest's own stretch of time. */
    private static long counted(Quest quest, LocalDate period, List<Done> done, int daysPerWeek) {
        Collection<Done> window = quest.getKind().periodic() ? Tally.within(done, quest.getKind(), period) : done;
        return Tally.of(quest.getMetric(), new Tally.Filter(quest.getSkill(), quest.getExerciseId()), window, daysPerWeek);
    }

    /** A quest shows up once the quest before it in its line was claimed. */
    private static boolean unlocked(Player player, Quest quest) {
        return quest.getRequires() == null || player.hasClaimed(quest.getRequires(), null);
    }

    private static ApiException noSuchQuest() {
        return new ApiException(HttpStatus.NOT_FOUND, "quest_not_found", "There is no such quest.");
    }

    private static ApiException locked() {
        return new ApiException(HttpStatus.CONFLICT, "quest_locked", "The quest before this one comes first.");
    }
}
