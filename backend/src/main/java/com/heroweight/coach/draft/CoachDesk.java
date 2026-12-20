package com.heroweight.coach.draft;

import com.heroweight.coach.ai.Brief;
import com.heroweight.coach.ai.Coach;
import com.heroweight.coach.ai.Suggestion;
import com.heroweight.coach.config.CoachProperties;
import com.heroweight.membership.Memberships;
import com.heroweight.membership.Tier;
import com.heroweight.platform.AfterCommit;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.training.Equipment;
import com.heroweight.training.Exercises;
import com.heroweight.training.RecentTraining;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Takes requests for a workout and says who may make one. The answer comes later: the request is
 * stored, {@link DraftBuilder} asks the AI once that is committed, and the app asks for the draft
 * until it is done.
 */
@Service
public class CoachDesk {

    private static final Logger log = LoggerFactory.getLogger(CoachDesk.class);

    private static final Duration DAY = Duration.ofDays(1);

    /**
     * How a player stands with the AI.
     *
     * @param available whether the app offers it to them at all
     * @param renews whether their tries come back with time, as they do with Plus and Plus Max
     * @param tries how many they get and {@code triesLeft} how many of them are not used
     * @param nextTryAt for tries that come back, when none is left: when there is one again
     * @param latest the last draft there is something to see of
     */
    public record State(
            boolean available,
            boolean consented,
            boolean renews,
            int tries,
            int triesLeft,
            Instant nextTryAt,
            Optional<CoachDraft> latest) {}

    /** How many workouts somebody can have built: within the window when they renew, otherwise ever. */
    private record Allowance(int tries, boolean renews) {}

    private final CoachDraftRepository drafts;
    private final CoachConsentRepository consents;
    private final DraftBuilder builder;
    private final Coach coach;
    private final Memberships memberships;
    private final Exercises exercises;
    private final RecentTraining recentTraining;
    private final CoachProperties properties;
    private final IdLocks locks;
    private final Clock clock;

    CoachDesk(
            CoachDraftRepository drafts,
            CoachConsentRepository consents,
            DraftBuilder builder,
            Coach coach,
            Memberships memberships,
            Exercises exercises,
            RecentTraining recentTraining,
            CoachProperties properties,
            IdLocks locks,
            Clock clock) {
        this.drafts = drafts;
        this.consents = consents;
        this.builder = builder;
        this.coach = coach;
        this.memberships = memberships;
        this.exercises = exercises;
        this.recentTraining = recentTraining;
        this.properties = properties;
        this.locks = locks;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public State stateOf(UUID userId) {
        Allowance allowance = allowanceOf(userId);
        int left = triesLeft(userId, allowance);
        return new State(
                availableTo(userId),
                consents.existsById(userId),
                allowance.renews(),
                allowance.tries(),
                left,
                allowance.renews() && left == 0 ? nextTryAt(userId, allowance) : null,
                drafts.findLatest(userId));
    }

    @Transactional
    public void agree(UUID userId) {
        locks.lock(userId);
        if (!consents.existsById(userId)) {
            consents.save(new CoachConsent(userId, clock.instant()));
            log.info("agreed to asking the AI");
        }
    }

    /** Takes the consent back. What was asked and proposed goes with it; which tries were used stays. */
    @Transactional
    public void withdraw(UUID userId) {
        locks.lock(userId);
        if (consents.existsById(userId)) {
            consents.deleteById(userId);
            log.info("took back agreeing to the AI");
        }
        drafts.stopAllOf(userId, clock.instant());
        drafts.removeTextOf(userId);
    }

    @Transactional(readOnly = true)
    public CoachDraft get(UUID userId, UUID id) {
        return drafts.findById(id)
                .filter(draft -> draft.getUserId().equals(userId))
                .orElseThrow(CoachDesk::notFound);
    }

    /** Takes a request in. Sending the same one again gives the draft it already started. */
    @Transactional
    public CoachDraft start(UUID userId, UUID id, DraftRequest request) {
        locks.lock(id);
        Optional<CoachDraft> known = drafts.findById(id);
        if (known.isPresent()) {
            if (!known.get().getUserId().equals(userId)) {
                throw new ApiException(HttpStatus.CONFLICT, "id_in_use", "That id is already in use.");
            }
            return known.get();
        }
        // Two requests at once would both find the last try free.
        locks.lock(userId);
        Allowance allowance = allowanceOf(userId);
        requireMayStart(userId, allowance);

        Brief brief = brief(userId, request);
        CoachDraft draft = drafts.save(new CoachDraft(id, userId, allowance.renews(), request, clock.instant()));
        log.atInfo()
                .addKeyValue("draftId", id)
                .addKeyValue("asMember", allowance.renews())
                .log("workout asked for");
        AfterCommit.run("building a workout", () -> builder.build(id, brief));
        return draft;
    }

    /** Removes everything about a purged account. */
    @Transactional
    void eraseAllOf(UUID userId) {
        drafts.deleteAllOf(userId);
        if (consents.existsById(userId)) {
            consents.deleteById(userId);
        }
    }

    /** Gives up on drafts that were lost, and removes the text of old ones. */
    @Transactional
    CleanUp cleanUp() {
        Instant now = clock.instant();
        return new CleanUp(
                drafts.giveUp(now.minus(properties.giveUpAfter()), now),
                drafts.removeText(now.minus(properties.textRetention())));
    }

    record CleanUp(int lost, int textRemoved) {}

    private boolean availableTo(UUID userId) {
        return coach.enabled() && memberships.isShownTo(userId);
    }

    /** Plus Lite has no tries of its own: its owner has the free ones, as anybody has. */
    private Allowance allowanceOf(UUID userId) {
        return switch (memberships.tierOf(userId).orElse(Tier.LITE)) {
            case LITE -> new Allowance(properties.freeDrafts(), false);
            case PLUS -> new Allowance(properties.plusDrafts(), true);
            case MAX -> new Allowance(properties.maxDrafts(), true);
        };
    }

    private int triesLeft(UUID userId, Allowance allowance) {
        int used = allowance.renews() ? drafts.countAsMember(userId, windowStart()) : drafts.countFree(userId);
        return Math.max(0, allowance.tries() - used);
    }

    /**
     * When fewer than the allowed number lie within the window again. Somebody who came down from a
     * larger tier can have used more than that, so it is not always the oldest one that matters.
     */
    private Instant nextTryAt(UUID userId, Allowance allowance) {
        return drafts.newestAsMember(userId, windowStart(), allowance.tries() - 1)
                .plus(properties.memberWindow());
    }

    private Instant windowStart() {
        return clock.instant().minus(properties.memberWindow());
    }

    private void requireMayStart(UUID userId, Allowance allowance) {
        if (!availableTo(userId)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE, "coach_unavailable", "Building workouts with AI is not available.");
        }
        if (!consents.existsById(userId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ai_consent_required",
                    "Agree to your request being sent to the AI first.");
        }
        if (triesLeft(userId, allowance) == 0) {
            throw allowance.renews()
                    ? new ApiException(
                            HttpStatus.TOO_MANY_REQUESTS,
                            "no_tries_left",
                            "You can have %d workouts built in %d days, and have had them."
                                    .formatted(
                                            allowance.tries(),
                                            properties.memberWindow().toDays()))
                    : new ApiException(
                            HttpStatus.PAYMENT_REQUIRED,
                            "membership_required",
                            "Your free tries are used. More workouts built with AI come with Plus and Plus Max.");
        }
        Instant dayAgo = clock.instant().minus(DAY);
        if (drafts.countByUserIdAndCreatedAtAfter(userId, dayAgo) >= properties.startsPerDay()) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS, "slow_down", "That is enough for one day. Try again tomorrow.");
        }
        int today = drafts.countByCreatedAtAfter(dayAgo);
        if (today >= properties.dailyCeiling()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "coach_busy",
                    "The AI has built all the workouts it can today. Try again tomorrow.");
        }
        if (today == properties.dailyCeiling() - 1) {
            // Said once, when the last one is given out, and not for everybody who is turned away.
            log.error("the daily ceiling for workouts built with AI is reached (heroweight.coach.daily-ceiling)");
        }
    }

    private Brief brief(UUID userId, DraftRequest request) {
        List<Exercises.Choice> all = exercises.available();
        Map<UUID, Exercises.Choice> byId =
                all.stream().collect(Collectors.toMap(Exercises.Choice::id, Function.identity()));
        // What needs no equipment can always be done.
        List<Exercises.Choice> possible = all.stream()
                .filter(choice -> request.equipment().isEmpty()
                        || choice.equipment() == Equipment.NONE
                        || request.equipment().contains(choice.equipment()))
                .toList();
        List<Brief.Trained> recent =
                recentTraining.since(userId, clock.instant().minus(properties.recentTraining())).stream()
                        .filter(done -> byId.containsKey(done.exerciseId()))
                        .map(done -> new Brief.Trained(byId.get(done.exerciseId()).slug(), done.sets()))
                        .toList();
        Suggestion change = request.changes() == null ? null : earlier(userId, request.changes(), byId);
        return new Brief(request.goal(), request.minutes(), request.wish(), possible, recent, change);
    }

    private Suggestion earlier(UUID userId, UUID id, Map<UUID, Exercises.Choice> byId) {
        Proposal proposal = get(userId, id).proposal();
        if (proposal == null) {
            throw notFound();
        }
        return new Suggestion(
                proposal.name(),
                proposal.why(),
                proposal.exercises().stream()
                        .filter(line -> byId.containsKey(line.exerciseId()))
                        .map(line -> new Suggestion.Line(
                                byId.get(line.exerciseId()).slug(),
                                line.targetSets(),
                                line.targetReps() != null ? line.targetReps() : line.targetSeconds()))
                        .toList());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "draft_not_found", "That workout is no longer here.");
    }
}
