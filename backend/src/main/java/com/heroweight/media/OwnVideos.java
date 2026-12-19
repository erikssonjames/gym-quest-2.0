package com.heroweight.media;

import com.heroweight.media.video.Videos;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * A player's own videos, as files to take away. The export of a player's data asks here: a video
 * is theirs to have a copy of, and the document itself only lists its row.
 */
@Service
public class OwnVideos {

    private final Videos videos;

    OwnVideos(Videos videos) {
        this.videos = videos;
    }

    /** Where one video can be fetched, and until when that address works. */
    public record Download(UUID videoId, URI url, Instant worksUntil) {}

    /**
     * An address for every video of this player that there is a checked file of. Hand them to
     * nobody but the player.
     */
    public List<Download> downloadsOf(UUID userId) {
        return videos.downloadsOf(userId).stream()
                .map(found -> new Download(found.videoId(), found.url(), found.worksUntil()))
                .toList();
    }
}
