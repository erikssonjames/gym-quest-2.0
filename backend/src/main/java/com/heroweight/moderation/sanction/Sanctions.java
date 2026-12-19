package com.heroweight.moderation.sanction;

import com.heroweight.identity.AccountAccess;
import com.heroweight.identity.UserDirectory;
import com.heroweight.moderation.ReviewDecided;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.moderation.SanctionImposed;
import com.heroweight.moderation.SanctionKind;
import com.heroweight.moderation.SanctionLifted;
import com.heroweight.moderation.review.Reviews;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The sanctions above an XP hold: taking back the XP of a workout, leaving a player out of
 * leaderboards, banning an account. A reviewer imposes one with a reason the player reads. The
 * player can appeal against each once; the appeal waits in the review queue like everything else,
 * and granting it lifts the sanction.
 *
 * <p>This module records the sanction and says so. What it means is done where the thing is kept:
 * integrity and progression take the XP back, identity refuses the banned account.
 */
@Service
public class Sanctions {

    private static final Logger log = LoggerFactory.getLogger(Sanctions.class);

    private final SanctionRepository sanctions;
    private final Reviews reviews;
    private final UserDirectory users;
    private final AccountAccess access;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Sanctions(
            SanctionRepository sanctions,
            Reviews reviews,
            UserDirectory users,
            AccountAccess access,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.sanctions = sanctions;
        this.reviews = reviews;
        this.users = users;
        this.access = access;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /**
     * Sanctions a player. The reviewer's phone names the sanction, so sending it twice imposes it
     * once.
     *
     * @param workoutId the workout whose XP is taken back; needed for an XP reversal, and only for that
     */
    @Transactional
    public Sanction impose(
            UUID reviewer, UUID sanctionId, UUID userId, SanctionKind kind, UUID workoutId, String reason) {
        locks.lock(sanctionId);
        Optional<Sanction> known = sanctions.findById(sanctionId);
        if (known.isPresent()) {
            return known.get();
        }
        if ((kind == SanctionKind.XP_REVERSAL) != (workoutId != null)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "invalid_sanction",
                    "Taking XP back needs the workout it was paid for, and no other sanction has one.");
        }
        if (reviewer.equals(userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "cannot_sanction_self", "You cannot sanction yourself.");
        }
        if (!users.exists(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "user_not_found", "No such user.");
        }
        // One sanction of a player at a time, so two reviewers do not both ban them.
        locks.lock(userId);
        boolean repeated = workoutId != null
                ? sanctions.existsByWorkoutId(workoutId)
                : sanctions.existsByUserIdAndKindAndLiftedAtIsNull(userId, kind);
        if (repeated) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "already_sanctioned",
                    workoutId != null
                            ? "The XP of that workout was taken back before."
                            : "That sanction is already in place for this player.");
        }

        Sanction sanction =
                sanctions.save(new Sanction(sanctionId, userId, kind, workoutId, reason.strip(), reviewer, clock.instant()));
        if (kind == SanctionKind.BAN) {
            access.ban(userId);
        }
        publisher.publishEvent(new SanctionImposed(sanctionId, userId, kind, workoutId));
        log.atInfo()
                .addKeyValue("sanctionId", sanctionId)
                .addKeyValue("sanctionKind", kind)
                .addKeyValue("sanctionedUserId", userId)
                .log("sanction imposed");
        return sanction;
    }

    /**
     * Lifts a sanction, and with it answers the appeal against it if one is waiting. Lifting twice
     * changes nothing.
     */
    @Transactional
    public void lift(UUID reviewer, UUID sanctionId, String note) {
        locks.lock(sanctionId);
        Sanction sanction = sanctions.findById(sanctionId).orElseThrow(Sanctions::noSuchSanction);
        if (sanction.isLifted()) {
            return;
        }
        String written = blankToNull(note);
        Instant now = clock.instant();
        if (sanction.hasOpenAppeal()) {
            sanction.decideAppeal(true, written, now);
            // Nobody is left to decide it in the queue.
            reviews.withdraw(ReviewKind.APPEAL, sanctionId, sanction.getUserId());
        }
        end(sanction, reviewer, written, now);
    }

    /**
     * The player's appeal against one of their sanctions: once per sanction, and only while it is
     * in place. It joins the review queue. Sending the same words again changes nothing.
     */
    @Transactional
    public Sanction appeal(UUID userId, UUID sanctionId, String text) {
        locks.lock(sanctionId);
        Sanction sanction = sanctions
                .findById(sanctionId)
                .filter(found -> found.getUserId().equals(userId))
                .orElseThrow(Sanctions::noSuchSanction);
        String words = text.strip();
        if (sanction.isAppealed()) {
            if (words.equals(sanction.getAppealText())) {
                return sanction;
            }
            throw new ApiException(
                    HttpStatus.CONFLICT, "already_appealed", "You have appealed against this before. That was the one appeal.");
        }
        if (sanction.isLifted()) {
            throw new ApiException(HttpStatus.CONFLICT, "sanction_lifted", "This no longer applies to you.");
        }

        sanction.appeal(words, clock.instant());
        reviews.open(new ReviewRequested(
                ReviewKind.APPEAL,
                sanctionId,
                userId,
                null,
                "Appeal against " + named(sanction.getKind()) + ".",
                List.of("The reason given: " + sanction.getReason(), "The player writes: " + words),
                null));
        log.atInfo().addKeyValue("sanctionId", sanctionId).log("sanction appealed");
        return sanction;
    }

    /**
     * A reviewer answered an appeal in the queue. This runs inside the transaction of that
     * decision, so the review and the sanction never disagree. Granting the appeal lifts the
     * sanction.
     */
    @EventListener
    public void on(ReviewDecided decision) {
        if (decision.kind() != ReviewKind.APPEAL) {
            return;
        }
        Sanction sanction = sanctions.findById(decision.subjectId()).orElse(null);
        if (sanction == null || !sanction.hasOpenAppeal()) {
            return;
        }
        Instant now = clock.instant();
        sanction.decideAppeal(decision.approved(), decision.note(), now);
        if (decision.approved() && !sanction.isLifted()) {
            end(sanction, decision.reviewerId(), decision.note(), now);
        }
    }

    /** Everything that was ever done about a player, the latest first. */
    @Transactional(readOnly = true)
    public List<Sanction> of(UUID userId) {
        return sanctions.findByUserIdOrderByImposedAtDescIdDesc(userId);
    }

    /**
     * The players who are left out of everything that compares players, right now: the ones
     * excluded from leaderboards, and the banned.
     */
    @Transactional(readOnly = true)
    public Set<UUID> leftOutOfLeaderboards() {
        return sanctions.findUserIdsUnder(List.of(SanctionKind.LEADERBOARD_EXCLUSION, SanctionKind.BAN));
    }

    /** Removes every sanction of a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        sanctions.deleteByUserId(userId);
    }

    private void end(Sanction sanction, UUID reviewer, String note, Instant now) {
        sanction.lift(reviewer, note, now);
        if (sanction.getKind() == SanctionKind.BAN) {
            access.unban(sanction.getUserId());
        }
        publisher.publishEvent(new SanctionLifted(
                sanction.getId(), sanction.getUserId(), sanction.getKind(), sanction.getWorkoutId()));
        log.atInfo()
                .addKeyValue("sanctionId", sanction.getId())
                .addKeyValue("sanctionKind", sanction.getKind())
                .addKeyValue("sanctionedUserId", sanction.getUserId())
                .log("sanction lifted");
    }

    private static String named(SanctionKind kind) {
        return switch (kind) {
            case XP_REVERSAL -> "XP that was taken back";
            case LEADERBOARD_EXCLUSION -> "being left out of leaderboards";
            case BAN -> "a ban";
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ApiException noSuchSanction() {
        return new ApiException(HttpStatus.NOT_FOUND, "sanction_not_found", "There is no such sanction.");
    }
}
