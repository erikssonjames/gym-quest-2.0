package com.heroweight.media;

import com.heroweight.media.video.Videos;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * What a module that asks for a video as evidence may ask media about it. A module checks here
 * before it publishes a {@code ReviewRequested} that names a video: media ignores a request that
 * names somebody else's video, or one that is not ready, and the review would then wait in the
 * queue with nothing to watch.
 */
@Service
public class VideoEvidence {

    private final Videos videos;

    VideoEvidence(Videos videos) {
        this.videos = videos;
    }

    /**
     * Whether this video can be handed in for a review by this player: it is theirs, it passed its
     * check, and it is not evidence for anything yet.
     */
    public boolean canBeHandedIn(UUID videoId, UUID userId) {
        return videos.canBeHandedIn(videoId, userId);
    }

    /** Where a video can be watched for the next few minutes. */
    public record Playback(URI playbackUrl, URI posterUrl, Integer durationMs) {}

    /**
     * Where a video a reviewer accepted can be watched. Empty for any other video. Media itself
     * shows a video to its owner and to reviewers only; a module that shows an accepted video to
     * anybody else asks here, and answers for who gets the addresses.
     */
    public Optional<Playback> ofAccepted(UUID videoId) {
        return videos.viewAccepted(videoId)
                .map(viewable -> new Playback(
                        viewable.playbackUrl(), viewable.posterUrl(), viewable.video().getDurationMs()));
    }

    /** How long a video runs, for one that passed its check. Empty for any other. */
    public Optional<Duration> lengthOf(UUID videoId) {
        return videos.lengthOf(videoId);
    }
}
