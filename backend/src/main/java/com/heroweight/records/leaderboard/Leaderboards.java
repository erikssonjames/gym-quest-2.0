package com.heroweight.records.leaderboard;

import com.heroweight.identity.Face;
import com.heroweight.identity.UserDirectory;
import com.heroweight.media.VideoEvidence;
import com.heroweight.moderation.LeaderboardExclusions;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.moderation.ReviewWithdrawn;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.records.Division;
import com.heroweight.records.LeaderboardEntered;
import com.heroweight.records.Measure;
import com.heroweight.records.personal.InWords;
import com.heroweight.records.personal.Mark;
import com.heroweight.records.personal.PersonalRecords;
import com.heroweight.records.personal.RecordBook;
import com.heroweight.records.personal.RecordedWorkout;
import com.heroweight.records.rules.RecordRulesInForce;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The leaderboards: one per exercise that has a standard, each once per division. A set gets on a
 * board when its player hands in a video of it and a reviewer accepts the video. A player's entry
 * is the best of their accepted sets, and it stands for as long as the workout it is from counts.
 *
 * <p>Like a personal record, a ranking is not stored. A board is put together from the accepted
 * submissions every time it is read, without the players moderation has left out.
 */
@Service
public class Leaderboards {

    private static final Logger log = LoggerFactory.getLogger(Leaderboards.class);

    /**
     * One place on a board.
     *
     * @param username the name its player goes by, or null if they have not picked one
     * @param face what its player is shown by
     */
    public record Entry(int rank, RecordSubmission submission, String username, Face face) {}

    /**
     * One board as one player stands on it, whatever the division.
     *
     * @param entry the player's best accepted set, or null
     * @param last the last video the player handed in for it, or null
     * @param best the player's personal record by the board's measure, or null: what they could hand in
     */
    public record Standing(RecordBoard board, RecordSubmission entry, RecordSubmission last, PersonalRecords.Best best) {}

    /**
     * Every board, as one player stands on them.
     *
     * @param leftOut the player is left out of leaderboards by a sanction. They still read them.
     * @param leaders who is first on each board in the player's division, by the board's id. A
     *     board nobody is on is missing.
     */
    public record Overview(
            Division division, boolean leftOut, List<Standing> boards, Map<String, Entry> leaders) {}

    /**
     * One board in one division.
     *
     * @param players how many players are on it
     * @param top its first places
     * @param mine the reader's own place, also when it is below the ones listed; null without one
     */
    public record Table(Standing standing, Division division, int players, List<Entry> top, Entry mine) {}

    private final BoardCatalog catalog;
    private final RecordSubmissionRepository submissions;
    private final RecordPlayerRepository players;
    private final RecordBook book;
    private final PersonalRecords personal;
    private final RecordRulesInForce rules;
    private final LeaderboardExclusions exclusions;
    private final UserDirectory users;
    private final VideoEvidence evidence;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Leaderboards(
            BoardCatalog catalog,
            RecordSubmissionRepository submissions,
            RecordPlayerRepository players,
            RecordBook book,
            PersonalRecords personal,
            RecordRulesInForce rules,
            LeaderboardExclusions exclusions,
            UserDirectory users,
            VideoEvidence evidence,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.catalog = catalog;
        this.submissions = submissions;
        this.players = players;
        this.book = book;
        this.personal = personal;
        this.rules = rules;
        this.exclusions = exclusions;
        this.users = users;
        this.evidence = evidence;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** Every board, with where the player stands on each. */
    @Transactional(readOnly = true)
    public Overview overview(UUID userId) {
        Mine mine = mine(userId);
        Division division = divisionOf(userId);
        Set<UUID> leftOut = exclusions.all();
        Map<String, RecordSubmission> first = new HashMap<>();
        for (RecordBoard board : catalog.boards()) {
            ranking(board.getId(), division, leftOut).stream()
                    .findFirst()
                    .ifPresent(best -> first.put(board.getId(), best));
        }
        Names names = named(
                first.values().stream().map(RecordSubmission::getUserId).distinct().toList());
        Map<String, Entry> leaders = new HashMap<>();
        first.forEach((boardId, best) -> leaders.put(boardId, entry(0, best, names)));
        return new Overview(
                division,
                leftOut.contains(userId),
                catalog.boards().stream().map(mine::standing).toList(),
                leaders);
    }

    /** One board in one division: its first places, and the reader's own. */
    @Transactional(readOnly = true)
    public Table table(UUID userId, String boardId, Division division) {
        RecordBoard board = catalog.board(boardId).orElseThrow(Leaderboards::noSuchBoard);
        List<RecordSubmission> ranked = ranking(boardId, division, exclusions.all());

        int listed = Math.min(ranked.size(), rules.get().board().size());
        int own = -1;
        for (int i = 0; i < ranked.size(); i++) {
            if (ranked.get(i).getUserId().equals(userId)) {
                own = i;
            }
        }
        List<UUID> shown = new ArrayList<>(
                ranked.subList(0, listed).stream().map(RecordSubmission::getUserId).toList());
        if (own >= 0) {
            shown.add(userId);
        }
        Names names = named(shown);
        List<Entry> top = new ArrayList<>();
        for (int i = 0; i < listed; i++) {
            top.add(entry(i, ranked.get(i), names));
        }
        return new Table(
                mine(userId).standing(board),
                division,
                ranked.size(),
                top,
                own < 0 ? null : entry(own, ranked.get(own), names));
    }

    /** The entries of a board in one division, the best first. A player's entry is the best of their accepted sets. */
    private List<RecordSubmission> ranking(String boardId, Division division, Set<UUID> leftOut) {
        Set<UUID> women = division == Division.WOMEN ? players.findIdsByDivision(Division.WOMEN) : null;
        Map<UUID, RecordSubmission> bestOf = new HashMap<>();
        for (RecordSubmission submission : submissions.findStandingOn(boardId)) {
            UUID player = submission.getUserId();
            if (leftOut.contains(player) || (women != null && !women.contains(player))) {
                continue;
            }
            bestOf.merge(player, submission, (held, next) -> next.ranksAbove(held) ? next : held);
        }
        List<RecordSubmission> ranked = new ArrayList<>(bestOf.values());
        ranked.sort((one, other) -> one == other ? 0 : one.ranksAbove(other) ? -1 : 1);
        return ranked;
    }

    /** Where the player competes. Saying the same again changes nothing. */
    @Transactional
    public Division compete(UUID userId, Division division) {
        locks.lock(userId);
        Instant now = clock.instant();
        players.findById(userId)
                .ifPresentOrElse(
                        player -> player.compete(division, now),
                        () -> players.save(new RecordPlayer(userId, division, now)));
        log.atInfo().addKeyValue("division", division).log("division chosen");
        return division;
    }

    /**
     * Hands in a video of a set, to put the set on a board. It goes to the review queue. The phone
     * names the submission, so handing in the same one again changes nothing.
     *
     * @param workoutId the workout the set is from: its best set of the board's exercise is what is handed in
     */
    @Transactional
    public Standing submit(UUID userId, String boardId, UUID submissionId, UUID workoutId, UUID videoId) {
        locks.lock(submissionId);
        Optional<RecordSubmission> known = submissions.findById(submissionId);
        if (known.isPresent()) {
            RecordSubmission sent = known.get();
            if (!sent.getUserId().equals(userId)
                    || !sent.getBoardId().equals(boardId)
                    || !sent.getWorkoutId().equals(workoutId)
                    || !sent.getVideoId().equals(videoId)) {
                throw new ApiException(
                        HttpStatus.CONFLICT, "submission_mismatch", "That is not what was handed in under this id.");
            }
            return mine(userId).standing(catalog.board(boardId).orElseThrow(Leaderboards::noSuchBoard));
        }

        RecordBoard board = catalog.board(boardId).orElseThrow(Leaderboards::noSuchBoard);
        // One video of a player at a time, so that the checks below hold.
        locks.lock(userId);
        if (exclusions.applyTo(userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "left_out_of_leaderboards", "You are left out of leaderboards.");
        }
        RecordedWorkout workout = book.counting(userId, workoutId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT,
                        "workout_not_counted",
                        "That session does not count, so nothing of it can be handed in."));
        Mark mark = workout.mark(board.getExerciseId(), board.getMeasure())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT, "no_set_for_board", "That session has no set for this leaderboard."));
        Standing standing = mine(userId).standing(board);
        if (standing.last() != null && standing.last().getStatus() == RecordSubmissionStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "already_submitted",
                    "A video for this leaderboard is already waiting for a reviewer.");
        }
        if (standing.entry() != null && mark.value().compareTo(standing.entry().getValue()) <= 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "not_an_improvement",
                    "You are on this leaderboard with as much already. Hand in a set that beats it.");
        }
        if (submissions.existsByVideoId(videoId) || !evidence.canBeHandedIn(videoId, userId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "video_not_ready", "That video cannot be handed in. Upload it again.");
        }
        if (board.getMeasure() == Measure.SECONDS && !runsFor(videoId, mark.seconds())) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "video_too_short", "The video is shorter than the hold it is to show.");
        }

        Instant now = clock.instant();
        RecordSubmission submission = submissions.save(new RecordSubmission(
                submissionId, userId, boardId, workoutId, videoId, mark, workout.getOccurredAt(), now));
        List<String> notes = new ArrayList<>();
        notes.add("It has to show: " + board.getStandard());
        notes.add("The set as the player logged it: %s.".formatted(InWords.logged(mark)));
        notes.add(
                standing.entry() == null
                        ? "The player is not on this leaderboard yet."
                        : "The player is on this leaderboard with %s."
                                .formatted(InWords.amount(board.getMeasure(), standing.entry().getValue())));
        if (divisionOf(userId) == Division.WOMEN) {
            notes.add("The player competes in the women's division.");
        }
        if (standing.last() != null && standing.last().getStatus() == RecordSubmissionStatus.REJECTED) {
            notes.add("An earlier video of the player for this leaderboard was turned down.");
        }
        publisher.publishEvent(new ReviewRequested(
                ReviewKind.RECORD_VIDEO,
                submissionId,
                userId,
                workout.getOccurredAt(),
                "A video for the %s leaderboard: %s."
                        .formatted(mark.exerciseName(), InWords.amount(board.getMeasure(), mark.value())),
                notes,
                videoId));
        log.atInfo()
                .addKeyValue("boardId", boardId)
                .addKeyValue("submissionId", submissionId)
                .addKeyValue("workoutId", workoutId)
                .addKeyValue("videoId", videoId)
                .log("record video handed in");
        return new Standing(board, standing.entry(), submission, standing.best());
    }

    /** A reviewer decided about a video. Accepted, its set is on the board; turned down, another can be handed in. */
    @Transactional
    public void decide(UUID userId, UUID submissionId, boolean approved, String note) {
        locks.lock(userId);
        submissions
                .findById(submissionId)
                .filter(submission -> submission.getStatus() == RecordSubmissionStatus.PENDING)
                .ifPresent(submission -> {
                    submission.decide(approved, note == null || note.isBlank() ? null : note.strip(), clock.instant());
                    if (approved) {
                        catalog.board(submission.getBoardId())
                                .ifPresent(board -> publisher.publishEvent(new LeaderboardEntered(
                                        submissionId,
                                        userId,
                                        submission.getWorkoutId(),
                                        board.getId(),
                                        submission.getExerciseName(),
                                        InWords.amount(board.getMeasure(), submission.getValue()),
                                        submission.getAchievedAt())));
                    }
                    log.atInfo()
                            .addKeyValue("boardId", submission.getBoardId())
                            .addKeyValue("submissionId", submissionId)
                            .addKeyValue("approved", approved)
                            .log("record video decided");
                });
    }

    /**
     * Where the video of a set that stands on a board can be watched. Anybody who can read the
     * board can watch the videos its places rest on: a place others can check is worth more than
     * one they have to believe. A video that was turned down, or still waits, or whose set no
     * longer stands, is for nobody else to watch.
     */
    @Transactional(readOnly = true)
    public VideoEvidence.Playback video(String boardId, UUID submissionId) {
        return submissions.findStandingOn(boardId).stream()
                .filter(submission -> submission.getId().equals(submissionId))
                .filter(submission -> !exclusions.applyTo(submission.getUserId()))
                .findFirst()
                .flatMap(submission -> evidence.ofAccepted(submission.getVideoId()))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "video_not_found", "There is no such video on this leaderboard."));
    }

    /**
     * A workout stopped counting. Videos of its sets that still wait for a reviewer leave the
     * queue. Accepted ones need nothing done: a board only lists sets whose workout counts.
     */
    @Transactional
    public void withdrawPending(UUID userId, UUID workoutId) {
        locks.lock(userId);
        Instant now = clock.instant();
        for (RecordSubmission submission :
                submissions.findByWorkoutIdAndStatus(workoutId, RecordSubmissionStatus.PENDING)) {
            submission.withdraw(now);
            publisher.publishEvent(new ReviewWithdrawn(ReviewKind.RECORD_VIDEO, submission.getId(), userId));
            log.atInfo()
                    .addKeyValue("boardId", submission.getBoardId())
                    .addKeyValue("submissionId", submission.getId())
                    .log("record video withdrawn");
        }
    }

    /** Removes everything leaderboards hold of a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        submissions.deleteByUserId(userId);
        players.findById(userId).ifPresent(players::delete);
    }

    private Division divisionOf(UUID userId) {
        return players.findById(userId).map(RecordPlayer::getDivision).orElse(Division.OPEN);
    }

    /** What a player has to do with the boards, read once per request. */
    private record Mine(
            Map<String, RecordSubmission> entries,
            Map<String, RecordSubmission> last,
            List<PersonalRecords.OfExercise> records) {

        Standing standing(RecordBoard board) {
            PersonalRecords.Best best = records.stream()
                    .filter(exercise -> exercise.exerciseId().equals(board.getExerciseId()))
                    .flatMap(exercise -> exercise.bests().stream())
                    .filter(candidate -> candidate.mark().measure() == board.getMeasure())
                    .findFirst()
                    .orElse(null);
            return new Standing(board, entries.get(board.getId()), last.get(board.getId()), best);
        }
    }

    private Mine mine(UUID userId) {
        Map<String, RecordSubmission> entries = new HashMap<>();
        submissions.findStandingOf(userId)
                .forEach(submission ->
                        entries.merge(submission.getBoardId(), submission, (held, next) -> next.ranksAbove(held) ? next : held));
        Map<String, RecordSubmission> last = new HashMap<>();
        submissions.findByUserIdOrderByCreatedAtAscIdAsc(userId).stream()
                // One whose workout went away before anyone decided says nothing the player can act on.
                .filter(submission -> submission.getStatus() != RecordSubmissionStatus.WITHDRAWN)
                .forEach(submission -> last.put(submission.getBoardId(), submission));
        return new Mine(entries, last, personal.of(userId));
    }

    /** What the players of some entries go by, and are shown by. */
    private record Names(Map<UUID, String> usernames, Map<UUID, Face> faces) {}

    private Names named(List<UUID> userIds) {
        return new Names(users.usernamesOf(userIds), users.facesOf(userIds));
    }

    private static Entry entry(int index, RecordSubmission submission, Names names) {
        UUID player = submission.getUserId();
        return new Entry(
                index + 1,
                submission,
                names.usernames().get(player),
                names.faces().getOrDefault(player, Face.NONE));
    }

    /** A hold can only be seen in a video that runs at least as long. */
    private boolean runsFor(UUID videoId, int seconds) {
        return evidence.lengthOf(videoId)
                .filter(length -> length.compareTo(Duration.ofSeconds(seconds)) >= 0)
                .isPresent();
    }

    private static ApiException noSuchBoard() {
        return new ApiException(HttpStatus.NOT_FOUND, "board_not_found", "There is no such leaderboard.");
    }
}
