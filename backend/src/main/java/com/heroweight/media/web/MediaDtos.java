package com.heroweight.media.web;

import com.heroweight.media.video.Video;
import com.heroweight.media.video.VideoSource;
import com.heroweight.media.video.VideoStatus;
import com.heroweight.media.video.Videos;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the media endpoints. */
final class MediaDtos {

    private MediaDtos() {}

    @Schema(name = "Video", description = "A video a player uploaded, and where it stands.")
    record VideoResponse(
            @NotNull UUID id,
            @Schema(
                            description = "UPLOADING: parts are still missing. UPLOADED, CHECKING: it is whole and being "
                                    + "checked; ask again shortly. READY: it can be played. FAILED: the check refused "
                                    + "it, `problem` says why. APPROVED, REJECTED: what a reviewer decided about it.")
                    @NotNull
                    VideoStatus status,
            @Schema(description = "Whether the phone recorded it for this upload or picked it from its videos.")
                    @NotNull
                    VideoSource source,
            @Schema(requiredMode = RequiredMode.REQUIRED) long sizeBytes,
            @Schema(description = "Known once it is checked.") Integer durationMs,
            @Schema(description = "As it is shown. Known once it is checked.") Integer width,
            Integer height,
            @Schema(description = "When the file says it was recorded. Missing when it does not say.") Instant recordedAt,
            @Schema(description = "Why the check refused it, as a sentence to show. Only with FAILED.") String problem,
            @Schema(description = "A reviewer is looking at it. It cannot be deleted meanwhile.", requiredMode = RequiredMode.REQUIRED)
                    boolean underReview,
            @Schema(description = "Where to play it from, for a few minutes. Missing while there is nothing to play.")
                    URI playbackUrl,
            @Schema(description = "One frame of it as a picture, for a few minutes. Missing when there is none.")
                    URI posterUrl,
            @NotNull Instant createdAt) {

        static VideoResponse of(Video video) {
            return of(new Videos.Viewable(video, null, null));
        }

        static VideoResponse of(Videos.Viewable viewable) {
            Video video = viewable.video();
            return new VideoResponse(
                    video.getId(),
                    video.getStatus(),
                    video.getSource(),
                    video.getSizeBytes(),
                    video.getDurationMs(),
                    video.getWidth(),
                    video.getHeight(),
                    video.getRecordedAt(),
                    video.getFailure() == null ? null : video.getFailure().message(),
                    video.isUnderReview(),
                    viewable.playbackUrl(),
                    viewable.posterUrl(),
                    video.getCreatedAt());
        }
    }

    @Schema(name = "StartVideoUploadRequest")
    record UploadRequest(
            @NotNull VideoSource source,
            @Schema(description = "The media type of the file, e.g. video/mp4.") @NotBlank @Size(max = 100)
                    String contentType,
            @Schema(description = "The size of the whole file.") @NotNull @Min(1) Long sizeBytes) {}

    @Schema(
            name = "VideoUpload",
            description = "How to send the file: cut it into parts of `partSize` bytes (the last one is what is "
                    + "left) and PUT each missing part, as it is and without credentials, to its address.")
    record UploadResponse(
            @NotNull VideoResponse video,
            @Schema(requiredMode = RequiredMode.REQUIRED) long partSize,
            @Schema(description = "The parts the store does not have yet. Empty when all are there.") @NotNull
                    List<PartResponse> parts) {

        static UploadResponse of(Videos.Upload upload) {
            return new UploadResponse(
                    VideoResponse.of(upload.video()),
                    upload.video().getPartSize(),
                    upload.missing().stream()
                            .map(part -> new PartResponse(part.number(), part.url()))
                            .toList());
        }
    }

    @Schema(name = "VideoPart")
    record PartResponse(
            @Schema(
                            description = "Counted from 1: part n is the bytes from (n-1) x partSize.",
                            requiredMode = RequiredMode.REQUIRED)
                    int number,
            @Schema(description = "Where to PUT it. The address works for a couple of hours.") @NotNull URI url) {}
}
