package com.heroweight.media.video;

import com.heroweight.media.config.MediaProperties;
import com.heroweight.media.storage.ObjectStore;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.platform.AfterCommit;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The videos players upload. A video is uploaded in parts straight to the object store, to
 * addresses this hands out; the phone names the video (UUIDv7), so asking again continues the same
 * upload with the parts that are still missing. Once it is whole it is checked, and from then on
 * it can be played, by its owner and by reviewers.
 *
 * <p>A video nothing was made of does not stay: every state but "approved" and "under review" has
 * a day after which row and file are removed.
 */
@Service
public class Videos {

    private static final Logger log = LoggerFactory.getLogger(Videos.class);

    /** Held while the room that is left is looked at and taken. Not the id of anything. */
    private static final UUID STORAGE = UUID.fromString("6d656469-6100-4000-8000-73746f726564");

    /** As many videos as one run of the clean-up removes. */
    private static final int REMOVED_PER_RUN = 100;

    /** One part of an upload that is still missing, and where to PUT it. */
    public record PartUrl(int number, URI url) {}

    /** A video and the parts of it the store does not have yet. */
    public record Upload(Video video, List<PartUrl> missing) {}

    /** A video with the addresses it can be watched at, where there is something to watch. */
    public record Viewable(Video video, URI playbackUrl, URI posterUrl) {}

    /** Where a video can be fetched as a file, and until when that address works. */
    public record Download(UUID videoId, URI url, Instant worksUntil) {}

    private final VideoRepository videos;
    private final ObjectStore store;
    private final VideoChecks checks;
    private final MediaProperties properties;
    private final IdLocks locks;
    private final Clock clock;

    Videos(
            VideoRepository videos,
            ObjectStore store,
            VideoChecks checks,
            MediaProperties properties,
            IdLocks locks,
            Clock clock) {
        this.videos = videos;
        this.store = store;
        this.checks = checks;
        this.properties = properties;
        this.locks = locks;
        this.clock = clock;
    }

    /**
     * Starts the upload of a video, or continues it: the answer lists the parts that are still
     * missing, each with an address to send it to.
     */
    @Transactional
    public Upload upload(UUID userId, UUID videoId, VideoSource source, String contentType, long sizeBytes) {
        locks.lock(videoId);
        Optional<Video> known = videos.findById(videoId);
        if (known.isPresent()) {
            Video video = known.filter(found -> found.getUserId().equals(userId)).orElseThrow(Videos::noSuchVideo);
            if (video.getSizeBytes() != sizeBytes || !video.getContentType().equals(contentType)) {
                throw new ApiException(
                        HttpStatus.CONFLICT, "video_mismatch", "That is not the file this upload was started with.");
            }
            return new Upload(video, missingParts(video));
        }

        if (!properties.videoContentTypes().contains(contentType)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "unsupported_video", "That kind of file cannot be uploaded as a video.");
        }
        if (sizeBytes > properties.maxVideoSize().toBytes()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "video_too_large",
                    "A video can be %d MB at most.".formatted(properties.maxVideoSize().toMegabytes()));
        }
        Instant now = clock.instant();
        // One upload of a player at a time, so that the count below holds.
        locks.lock(userId);
        if (videos.countByUserIdAndCreatedAtAfter(userId, now.minus(Duration.ofDays(1)))
                >= properties.dailyVideos()) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS, "too_many_videos", "That is enough videos for one day. Try again tomorrow.");
        }

        locks.lock(STORAGE);
        long stored = videos.storedBytes();
        if (stored + sizeBytes > properties.maxStored().toBytes()) {
            log.atWarn()
                    .addKeyValue("storedBytes", stored)
                    .addKeyValue("sizeBytes", sizeBytes)
                    .log("a video was refused because the store is full (heroweight.media.max-stored)");
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "video_storage_full",
                    "There is no room for more videos right now. Try again another day.");
        }

        String uploadId = store.startUpload(keyOf(userId, videoId), contentType);
        Video video = videos.save(new Video(
                videoId,
                userId,
                source,
                contentType,
                sizeBytes,
                properties.partSize().toBytes(),
                uploadId,
                now,
                now.plus(properties.uploadWindow())));
        log.atInfo()
                .addKeyValue("videoId", videoId)
                .addKeyValue("sizeBytes", sizeBytes)
                .addKeyValue("videoSource", source)
                .log("video upload started");
        return new Upload(video, missingParts(video));
    }

    /**
     * Says that every part was sent. The store is asked whether that is so; if it is, the parts
     * become the file and the check is started. Saying it again changes nothing.
     */
    @Transactional
    public Video finishUpload(UUID userId, UUID videoId) {
        locks.lock(videoId);
        Video video = own(userId, videoId);
        if (video.getStatus() != VideoStatus.UPLOADING) {
            return video;
        }
        List<ObjectStore.Part> parts = store.parts(video.key(), video.getUploadId());
        boolean whole = parts.size() == video.partCount()
                && parts.stream().allMatch(part -> part.size() == video.sizeOfPart(part.number()));
        if (whole) {
            store.finishUpload(video.key(), video.getUploadId(), parts);
        } else if (!parts.isEmpty() || !store.exists(video.key())) {
            // No parts and a file would mean the store joined them before, and we never got to note it.
            throw new ApiException(
                    HttpStatus.CONFLICT, "upload_incomplete", "Not every part of the video has arrived yet.");
        }
        video.uploaded(clock.instant());
        // The check reads the whole file, so it does not hold up the answer.
        AfterCommit.run("checking an uploaded video", () -> checks.check(videoId));
        log.atInfo().addKeyValue("videoId", videoId).log("video uploaded");
        return video;
    }

    /** A video, for its owner or for a reviewer, with addresses to watch it at. */
    @Transactional(readOnly = true)
    public Viewable view(UUID callerId, boolean reviewer, UUID videoId) {
        Video video = videos.findById(videoId)
                .filter(found -> reviewer || found.getUserId().equals(callerId))
                .orElseThrow(Videos::noSuchVideo);
        if (!VideoStatus.PLAYABLE.contains(video.getStatus())) {
            return new Viewable(video, null, null);
        }
        return new Viewable(
                video,
                store.readUrl(video.key(), properties.playbackUrlTtl()),
                video.hasPoster() ? store.readUrl(video.posterKey(), properties.playbackUrlTtl()) : null);
    }

    /** A video a reviewer accepted, with addresses to watch it at, for whoever another module shows it to. */
    @Transactional(readOnly = true)
    public Optional<Viewable> viewAccepted(UUID videoId) {
        return videos.findById(videoId)
                .filter(video -> video.getStatus() == VideoStatus.APPROVED)
                .map(video -> new Viewable(
                        video,
                        store.readUrl(video.key(), properties.playbackUrlTtl()),
                        video.hasPoster() ? store.readUrl(video.posterKey(), properties.playbackUrlTtl()) : null));
    }

    /** An address for every video of a player that there is a checked file of, for their own copy. */
    @Transactional(readOnly = true)
    public List<Download> downloadsOf(UUID userId) {
        Instant worksUntil = clock.instant().plus(properties.playbackUrlTtl());
        return videos.findByUserId(userId).stream()
                .filter(video -> VideoStatus.PLAYABLE.contains(video.getStatus()))
                .map(video -> new Download(
                        video.getId(), store.readUrl(video.key(), properties.playbackUrlTtl()), worksUntil))
                .toList();
    }

    /**
     * Removes a video its owner no longer wants: an upload they gave up, or a video they made
     * nothing of. One that a reviewer is looking at, or has accepted, stays.
     */
    @Transactional
    public void delete(UUID userId, UUID videoId) {
        locks.lock(videoId);
        Video video = own(userId, videoId);
        if (video.isUnderReview() || video.getStatus() == VideoStatus.APPROVED) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "video_in_use", "This video is evidence for something, and stays with it.");
        }
        remove(video);
    }

    /** Whether {@link #handIn} would take this video from this player: theirs, checked, and not handed in yet. */
    @Transactional(readOnly = true)
    public boolean canBeHandedIn(UUID videoId, UUID userId) {
        return videos.findById(videoId)
                .filter(video -> video.getUserId().equals(userId))
                .filter(video -> video.getStatus() == VideoStatus.READY && !video.isUnderReview())
                .isPresent();
    }

    /** How long a video runs, once its check has measured it. */
    @Transactional(readOnly = true)
    public Optional<Duration> lengthOf(UUID videoId) {
        return videos.findById(videoId).map(Video::getDurationMs).map(Duration::ofMillis);
    }

    /**
     * A video was handed in with something a reviewer will decide. From now on it is kept until
     * the decision. Only its owner's checked video can be handed in, and only for one thing.
     */
    @Transactional
    public void handIn(UUID videoId, UUID userId, ReviewKind kind, UUID subjectId) {
        locks.lock(videoId);
        Optional<Video> ready = videos.findById(videoId)
                .filter(video -> video.getUserId().equals(userId))
                .filter(video -> video.getStatus() == VideoStatus.READY && !video.isUnderReview());
        if (ready.isEmpty()) {
            log.atWarn()
                    .addKeyValue("videoId", videoId)
                    .addKeyValue("reviewKind", kind)
                    .log("a review names a video that is not ready to be handed in");
            return;
        }
        ready.get().handIn(kind, subjectId);
    }

    /** The reviewer decided. An approved video stays; a rejected one is kept for a while, then removed. */
    @Transactional
    public void decide(UUID videoId, boolean approved) {
        locks.lock(videoId);
        videos.findById(videoId).filter(Video::isUnderReview).ifPresent(video -> {
            Instant now = clock.instant();
            video.decide(approved, now, approved ? null : now.plus(properties.rejectedRetention()));
            log.atInfo().addKeyValue("videoId", videoId).addKeyValue("approved", approved).log("video decided");
        });
    }

    /** What a video was handed in for went away undecided. Nothing is made of the video any more. */
    @Transactional
    public void takeBack(ReviewKind kind, UUID subjectId) {
        videos.findByReviewKindAndReviewSubjectId(kind, subjectId)
                .filter(Video::isUnderReview)
                .ifPresent(video -> video.takeBack(clock.instant().plus(properties.unusedRetention())));
    }

    /** Removes the videos whose time is up, files and all. Returns how many. */
    @Transactional
    public int removeDue() {
        List<Video> due =
                videos.findByDeleteAfterLessThanEqualOrderByDeleteAfter(clock.instant(), Limit.of(REMOVED_PER_RUN));
        due.forEach(this::remove);
        return due.size();
    }

    /** Removes every video of a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        videos.findByUserId(userId).forEach(this::remove);
    }

    /** The parts the store does not have, or has in the wrong size, each with an address to send it to. */
    private List<PartUrl> missingParts(Video video) {
        if (video.getStatus() != VideoStatus.UPLOADING) {
            return List.of();
        }
        Map<Integer, Long> arrived = store.parts(video.key(), video.getUploadId()).stream()
                .collect(Collectors.toMap(ObjectStore.Part::number, ObjectStore.Part::size, (first, second) -> second));
        List<PartUrl> missing = new ArrayList<>();
        for (int number = 1; number <= video.partCount(); number++) {
            if (!Long.valueOf(video.sizeOfPart(number)).equals(arrived.get(number))) {
                missing.add(new PartUrl(
                        number, store.partUrl(video.key(), video.getUploadId(), number, properties.uploadUrlTtl())));
            }
        }
        return missing;
    }

    /** Files first: if the store fails, the row is still there for the next try. */
    private void remove(Video video) {
        if (video.getUploadId() != null) {
            store.abortUpload(video.key(), video.getUploadId());
        }
        store.delete(video.keys());
        videos.delete(video);
        log.atInfo()
                .addKeyValue("videoId", video.getId())
                .addKeyValue("videoStatus", video.getStatus())
                .log("video removed");
    }

    private Video own(UUID userId, UUID videoId) {
        return videos.findById(videoId)
                .filter(video -> video.getUserId().equals(userId))
                .orElseThrow(Videos::noSuchVideo);
    }

    private static String keyOf(UUID userId, UUID videoId) {
        return "videos/" + userId + "/" + videoId;
    }

    private static ApiException noSuchVideo() {
        return new ApiException(HttpStatus.NOT_FOUND, "video_not_found", "There is no such video.");
    }
}
