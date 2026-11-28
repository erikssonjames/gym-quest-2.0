package com.gymquest.integrity.assessment;

import com.gymquest.identity.UserDirectory;
import com.gymquest.integrity.Logging;
import com.gymquest.integrity.WorkoutAssessed;
import com.gymquest.integrity.WorkoutReviewed;
import com.gymquest.integrity.assessment.Plausibility.Baseline;
import com.gymquest.integrity.assessment.Plausibility.History;
import com.gymquest.integrity.assessment.WorkoutAssessmentRepository.VolumeHistory;
import com.gymquest.integrity.rules.IntegrityRules;
import com.gymquest.integrity.rules.IntegrityRulesInForce;
import com.gymquest.platform.ApiException;
import com.gymquest.platform.IdLocks;
import com.gymquest.platform.Ids;
import com.gymquest.training.LoggedSet;
import com.gymquest.training.WorkoutFinished;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What integrity knows about workouts: every finished workout is assessed once, the assessment is
 * kept, and progression is told what to pay on. A workout whose XP is held waits here for a
 * reviewer. Everything that reacts to an event can be asked twice and does nothing the second time.
 */
@Service
public class Assessments {

    private static final Logger log = LoggerFactory.getLogger(Assessments.class);

    /** As many open holds as one answer lists. */
    static final int MAX_HOLDS = 100;

    /** One flag, as the player and a reviewer read it. */
    public record Note(FlagRule rule, Severity severity, String message) {}

    /** What the rules made of one workout, for its player. */
    public record Check(UUID workoutId, AssessmentStatus status, Logging logging, List<Note> notes) {}

    /**
     * A workout whose XP waits for a reviewer.
     *
     * @param username the name its player goes by, or null if they have not picked one
     * @param trust the trust score of its player
     */
    public record Hold(
            UUID workoutId,
            UUID userId,
            String username,
            Instant occurredAt,
            Instant assessedAt,
            int setCount,
            BigDecimal volumeKg,
            int trust,
            List<Note> notes) {}

    private final WorkoutAssessmentRepository assessments;
    private final FlagRepository flags;
    private final ExerciseRecordRepository records;
    private final IntegrityRulesInForce rules;
    private final UserDirectory users;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Assessments(
            WorkoutAssessmentRepository assessments,
            FlagRepository flags,
            ExerciseRecordRepository records,
            IntegrityRulesInForce rules,
            UserDirectory users,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.assessments = assessments;
        this.flags = flags;
        this.records = records;
        this.rules = rules;
        this.users = users;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /**
     * Assesses a finished workout and tells progression what came of it. The assessment and the
     * event are stored in one transaction, so there is never one without the other.
     */
    @Transactional
    public void assess(WorkoutFinished workout) {
        // One workout of a player at a time, so each is compared with all the ones before it.
        locks.lock(workout.userId());
        if (assessments.existsById(workout.workoutId())) {
            // Assessed already, or deleted before it could be.
            return;
        }

        IntegrityRulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        History history = historyOf(workout, current.rules(), now);
        Plausibility.Result result = Plausibility.assess(current.rules(), workout, history);

        AssessmentStatus status = result.held()
                ? AssessmentStatus.HELD
                : result.findings().isEmpty() ? AssessmentStatus.CLEAR : AssessmentStatus.FLAGGED;
        // The assessment goes first: its flags and records point at it.
        assessments.save(new WorkoutAssessment(
                workout.workoutId(),
                workout.userId(),
                status,
                result.severity(),
                result.logging(),
                result.occurredAt(),
                workout.sets().size(),
                result.volumeKg(),
                current.version(),
                now));
        result.findings()
                .forEach(finding -> flags.save(new Flag(
                        Ids.newId(),
                        workout.workoutId(),
                        workout.userId(),
                        finding.rule(),
                        finding.severity(),
                        finding.message(),
                        now)));
        result.bestLoads()
                .forEach((exerciseId, load) -> records.save(new ExerciseRecord(
                        Ids.newId(),
                        workout.workoutId(),
                        workout.userId(),
                        exerciseId,
                        BigDecimal.valueOf(load).setScale(2, RoundingMode.HALF_UP),
                        result.occurredAt())));

        publisher.publishEvent(new WorkoutAssessed(
                workout.workoutId(),
                workout.userId(),
                result.occurredAt(),
                result.logging(),
                result.held(),
                result.sets()));
        log.atInfo()
                .addKeyValue("workoutId", workout.workoutId())
                .addKeyValue("status", status)
                .addKeyValue("logging", result.logging())
                .addKeyValue("flags", result.findings().stream().map(finding -> finding.rule().name()).toList())
                .addKeyValue("trust", history.trust())
                .addKeyValue("rulesVersion", current.version())
                .log("workout assessed");
    }

    /**
     * The player deleted a workout. Its assessment stays, marked as deleted, and no longer counts
     * as their history. If the workout was not assessed yet, a row is left in its place so that the
     * assessment still on its way finds the workout closed.
     */
    @Transactional
    public void forget(UUID userId, UUID workoutId) {
        locks.lock(userId);
        Instant now = clock.instant();
        Optional<WorkoutAssessment> known = assessments.findById(workoutId);
        if (known.isEmpty()) {
            assessments.save(WorkoutAssessment.unseen(workoutId, userId, rules.get().version(), now));
            return;
        }
        known.get().markDeleted(now);
        records.deleteByWorkoutId(workoutId);
    }

    /** Removes everything integrity holds for a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        locks.lock(userId);
        records.deleteByUserId(userId);
        flags.deleteByUserId(userId);
        assessments.deleteByUserId(userId);
    }

    /** What the rules made of one of the player's workouts. Empty while it has not been assessed. */
    @Transactional(readOnly = true)
    public Optional<Check> check(UUID userId, UUID workoutId) {
        return assessments
                .findById(workoutId)
                .filter(assessment -> assessment.getUserId().equals(userId))
                .filter(assessment -> assessment.getStatus() != AssessmentStatus.UNSEEN)
                .map(assessment -> new Check(
                        workoutId,
                        assessment.getStatus(),
                        assessment.getLogging(),
                        notesOf(Set.of(workoutId)).getOrDefault(workoutId, List.of())));
    }

    /** The workouts whose XP waits for a reviewer, the one that has waited longest first. */
    @Transactional(readOnly = true)
    public List<Hold> openHolds() {
        List<WorkoutAssessment> open = assessments.findOpenHolds(Limit.of(MAX_HOLDS));
        Map<UUID, List<Note>> notes =
                notesOf(open.stream().map(WorkoutAssessment::getId).toList());
        Map<UUID, String> usernames = users.usernamesOf(
                open.stream().map(WorkoutAssessment::getUserId).collect(Collectors.toSet()));
        IntegrityRules.Trust trust = rules.get().rules().trust();
        return open.stream()
                .map(assessment -> new Hold(
                        assessment.getId(),
                        assessment.getUserId(),
                        usernames.get(assessment.getUserId()),
                        assessment.getOccurredAt(),
                        assessment.getAssessedAt(),
                        assessment.getSetCount(),
                        assessment.getVolumeKg(),
                        Trust.score(trust, assessments.tally(assessment.getUserId())),
                        notes.getOrDefault(assessment.getId(), List.of())))
                .toList();
    }

    /**
     * Records a reviewer's decision about held XP and tells progression. Deciding the same way
     * twice is fine; a hold that was decided otherwise, or whose workout is gone, is closed.
     */
    @Transactional
    public void decide(UUID reviewer, UUID workoutId, boolean approved, String note) {
        UUID userId = assessments.findUserIdOf(workoutId).orElseThrow(Assessments::noSuchHold);
        // The player may be deleting the workout at this moment.
        locks.lock(userId);
        WorkoutAssessment assessment = assessments.findById(workoutId).orElseThrow(Assessments::noSuchHold);

        AssessmentStatus decided = approved ? AssessmentStatus.APPROVED : AssessmentStatus.REJECTED;
        if (assessment.getStatus() == decided && !assessment.isDeleted()) {
            return;
        }
        if (assessment.getStatus() == AssessmentStatus.UNSEEN
                || assessment.getStatus() == AssessmentStatus.CLEAR
                || assessment.getStatus() == AssessmentStatus.FLAGGED) {
            throw noSuchHold();
        }
        if (!assessment.isOpenHold()) {
            throw new ApiException(HttpStatus.CONFLICT, "hold_closed", "That hold is no longer open.");
        }

        assessment.review(approved, reviewer, note == null || note.isBlank() ? null : note.strip(), clock.instant());
        publisher.publishEvent(new WorkoutReviewed(workoutId, userId, approved));
        log.atInfo()
                .addKeyValue("workoutId", workoutId)
                .addKeyValue("heldUserId", userId)
                .addKeyValue("approved", approved)
                .log("hold decided");
    }

    /** What is known of the player before this workout: their baselines, their biggest workout, their trust. */
    private History historyOf(WorkoutFinished workout, IntegrityRules current, Instant now) {
        Instant since = now.minus(Duration.ofDays(current.baseline().windowDays()));
        Set<UUID> exerciseIds =
                workout.sets().stream().map(LoggedSet::exerciseId).collect(Collectors.toSet());
        Map<UUID, Baseline> baselines =
                records.bests(workout.userId(), exerciseIds, since, AssessmentStatus.COUNTED).stream()
                        .collect(Collectors.toMap(
                                ExerciseRecordRepository.Best::exerciseId,
                                best -> new Baseline(best.bestLoad().doubleValue(), best.workouts())));
        VolumeHistory volume = assessments.volumeHistory(workout.userId(), since, AssessmentStatus.COUNTED);
        return new History(
                baselines,
                volume.biggestKg() == null ? 0 : volume.biggestKg().doubleValue(),
                volume.workouts(),
                Trust.score(current.trust(), assessments.tally(workout.userId())));
    }

    private Map<UUID, List<Note>> notesOf(Collection<UUID> workoutIds) {
        if (workoutIds.isEmpty()) {
            return Map.of();
        }
        return flags.findByWorkoutIdInOrderByCreatedAtAscIdAsc(workoutIds).stream()
                .collect(Collectors.groupingBy(
                        Flag::getWorkoutId,
                        Collectors.mapping(
                                flag -> new Note(flag.getRule(), flag.getSeverity(), flag.getMessage()),
                                Collectors.toList())));
    }

    private static ApiException noSuchHold() {
        return new ApiException(HttpStatus.NOT_FOUND, "hold_not_found", "No XP is held for that workout.");
    }
}
