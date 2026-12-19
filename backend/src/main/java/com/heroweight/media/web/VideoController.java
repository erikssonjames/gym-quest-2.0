package com.heroweight.media.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.identity.Role;
import com.heroweight.media.video.Videos;
import com.heroweight.media.web.MediaDtos.UploadRequest;
import com.heroweight.media.web.MediaDtos.UploadResponse;
import com.heroweight.media.web.MediaDtos.VideoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Videos: uploading one in parts, and watching it. The file never passes through here; these
 * endpoints hand out the addresses it is sent to and played from.
 */
@RestController
@RequestMapping("/api/v1/media/videos")
@Tag(name = "media")
@SecurityRequirement(name = "accessToken")
class VideoController {

    private final Videos videos;

    VideoController(Videos videos) {
        this.videos = videos;
    }

    @PutMapping("/{videoId}")
    @Operation(
            operationId = "startVideoUpload",
            summary = "Start uploading a video, or pick the upload up again",
            description = "The app chooses the id (UUIDv7). The answer lists the parts that are still missing, so "
                    + "after a lost connection the same request says where to go on. `unsupported_video` and "
                    + "`video_too_large` refuse the file, `too_many_videos` the day's count, "
                    + "`video_storage_full` any new video while there is no room, and `video_mismatch` an id that was started with another file.")
    UploadResponse upload(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID videoId,
            @Valid @RequestBody UploadRequest request) {
        return UploadResponse.of(
                videos.upload(caller.userId(), videoId, request.source(), request.contentType(), request.sizeBytes()));
    }

    @PostMapping("/{videoId}/completion")
    @Operation(
            operationId = "finishVideoUpload",
            summary = "Say that every part was sent",
            description = "The video is then checked, which takes a moment: ask for it again until it is READY "
                    + "or FAILED. `upload_incomplete` when a part is missing; start the upload again to "
                    + "learn which. Saying it twice changes nothing.")
    VideoResponse finish(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID videoId) {
        return VideoResponse.of(videos.finishUpload(caller.userId(), videoId));
    }

    @GetMapping("/{videoId}")
    @Operation(
            operationId = "getVideo",
            summary = "A video, with where to play it from",
            description = "For its owner, and for admins, who review it. The addresses in the answer work for "
                    + "a few minutes; ask again for new ones.")
    VideoResponse get(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID videoId) {
        return VideoResponse.of(videos.view(caller.userId(), caller.has(Role.ADMIN), videoId));
    }

    @DeleteMapping("/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteVideo",
            summary = "Remove a video, or give up its upload",
            description = "`video_in_use` when a reviewer is looking at it or has accepted it: it then stays "
                    + "with what it is evidence for.")
    void delete(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID videoId) {
        videos.delete(caller.userId(), videoId);
    }
}
