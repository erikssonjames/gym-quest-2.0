package com.heroweight.media.video;

import com.heroweight.media.config.MediaProperties;
import com.heroweight.media.storage.ObjectStore;
import com.heroweight.media.video.VideoInspector.Inspection;
import com.heroweight.platform.IdLocks;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The check every uploaded video goes through before anybody is asked to watch it: is it a video,
 * and is it short enough. It also takes the poster frame. The file is copied out of the store to
 * look at it, which takes a while, so the check runs outside any transaction: it marks the video
 * as being checked, does the work, and writes down what came of it.
 *
 * <p>A check that fails for a reason of its own (the store is away, ffprobe is not installed) is
 * tried again by the job, a few times. Then the video is given up, and the player is told to
 * upload it again.
 */
@Component
public class VideoChecks {

    private static final Logger log = LoggerFactory.getLogger(VideoChecks.class);

    /** As many videos as one run of the job checks. */
    private static final int CHECKED_PER_RUN = 10;

    /** What a check needs to know about its video once the transaction that marked it is over. */
    private record Marked(String key, String posterKey) {}

    private record Outcome(Inspection inspection, boolean hasPoster, VideoFailure failure) {}

    private final VideoRepository videos;
    private final ObjectStore store;
    private final VideoInspector inspector;
    private final MediaProperties properties;
    private final IdLocks locks;
    private final TransactionTemplate transaction;
    private final Clock clock;

    VideoChecks(
            VideoRepository videos,
            ObjectStore store,
            VideoInspector inspector,
            MediaProperties properties,
            IdLocks locks,
            PlatformTransactionManager transactions,
            Clock clock) {
        this.videos = videos;
        this.store = store;
        this.inspector = inspector;
        this.properties = properties;
        this.locks = locks;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    /** Checks the videos that wait for it. Returns how many it looked at. */
    public int checkWaiting() {
        List<UUID> waiting = transaction.execute(status ->
                videos.findToCheck(clock.instant().minus(properties.checkTimeout().multipliedBy(2)), Limit.of(CHECKED_PER_RUN)));
        waiting.forEach(this::check);
        return waiting.size();
    }

    /** Checks one video, unless it is being checked already or does not wait for a check. */
    public void check(UUID videoId) {
        Optional<Marked> marked = transaction.execute(status -> mark(videoId));
        if (marked.isEmpty()) {
            return;
        }
        Outcome outcome;
        try {
            outcome = look(marked.get());
        } catch (RuntimeException | IOException e) {
            log.atError().addKeyValue("videoId", videoId).setCause(e).log("video check did not finish");
            transaction.executeWithoutResult(status ->
                    videos.findById(videoId).filter(VideoChecks::beingChecked).ifPresent(Video::checkLater));
            return;
        }
        transaction.executeWithoutResult(status -> note(videoId, outcome));
    }

    /** Takes the video for this check, or gives it up when too many checks have failed already. */
    private Optional<Marked> mark(UUID videoId) {
        locks.lock(videoId);
        Instant now = clock.instant();
        Instant stale = now.minus(properties.checkTimeout().multipliedBy(2));
        Optional<Video> waiting = videos.findById(videoId)
                .filter(video -> video.getStatus() == VideoStatus.UPLOADED
                        || (beingChecked(video) && video.getCheckStartedAt().isBefore(stale)));
        if (waiting.isEmpty()) {
            return Optional.empty();
        }
        Video video = waiting.get();
        if (video.getCheckAttempts() >= properties.maxCheckAttempts()) {
            video.failed(VideoFailure.CHECK_FAILED, now, now.plus(properties.unusedRetention()));
            log.atError().addKeyValue("videoId", videoId).log("video given up after repeated failed checks");
            return Optional.empty();
        }
        video.startCheck(now);
        return Optional.of(new Marked(video.key(), video.posterKey()));
    }

    private Outcome look(Marked video) throws IOException {
        Path work = Files.createTempDirectory("heroweight-video");
        try {
            Path file = work.resolve("video");
            store.download(video.key(), file);
            Optional<Inspection> inspection = inspector.inspect(file);
            if (inspection.isEmpty()) {
                return new Outcome(null, false, VideoFailure.NOT_A_VIDEO);
            }
            if (inspection.get().durationMs() > properties.maxVideoDuration().toMillis()) {
                return new Outcome(inspection.get(), false, VideoFailure.TOO_LONG);
            }
            Path poster = work.resolve("poster.jpg");
            boolean hasPoster = inspector.poster(file, inspection.get(), poster);
            if (hasPoster) {
                store.put(video.posterKey(), poster, "image/jpeg");
            }
            return new Outcome(inspection.get(), hasPoster, null);
        } finally {
            try (Stream<Path> files = Files.walk(work)) {
                files.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        }
    }

    private void note(UUID videoId, Outcome outcome) {
        locks.lock(videoId);
        // It may have been deleted while it was looked at.
        Optional<Video> checked = videos.findById(videoId).filter(VideoChecks::beingChecked);
        if (checked.isEmpty()) {
            return;
        }
        Video video = checked.get();
        Instant now = clock.instant();
        Instant unusedUntil = now.plus(properties.unusedRetention());
        if (outcome.failure() != null) {
            video.failed(outcome.failure(), now, unusedUntil);
        } else {
            Inspection found = outcome.inspection();
            video.ready(
                    (int) found.durationMs(),
                    found.width(),
                    found.height(),
                    found.recordedAt(),
                    outcome.hasPoster(),
                    now,
                    unusedUntil);
        }
        log.atInfo()
                .addKeyValue("videoId", videoId)
                .addKeyValue("videoStatus", video.getStatus())
                .addKeyValue("failure", outcome.failure())
                .log("video checked");
    }

    private static boolean beingChecked(Video video) {
        return video.getStatus() == VideoStatus.CHECKING;
    }
}
