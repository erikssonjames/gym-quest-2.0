package com.heroweight.identity.web;

import com.heroweight.identity.account.ProfilePictures;
import com.heroweight.platform.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hands out profile pictures. Public, because an image on a screen is fetched without a token; the
 * address is a random id that only the API gives out, to people who can see the player.
 */
@RestController
@RequestMapping("/api/v1/pictures")
@Tag(name = "me")
class PictureController {

    /**
     * The address of a picture never shows another one, so a phone may keep it. Only the phone: a
     * cache in between would go on handing out a picture that was taken down.
     */
    private static final CacheControl ON_THE_PHONE =
            CacheControl.maxAge(Duration.ofDays(1)).cachePrivate();

    private final ProfilePictures pictures;

    PictureController(ProfilePictures pictures) {
        this.pictures = pictures;
    }

    @GetMapping("/{pictureId}")
    @Operation(
            operationId = "getPicture",
            summary = "A player's picture",
            description = "A square JPEG, 512 pixels wide. `picture_not_found` once it was replaced or taken down.")
    @ApiResponse(
            responseCode = "200",
            content =
                    @Content(
                            mediaType = MediaType.IMAGE_JPEG_VALUE,
                            schema = @Schema(type = "string", format = "binary")))
    ResponseEntity<byte[]> picture(@PathVariable UUID pictureId) {
        byte[] image = pictures.read(pictureId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "picture_not_found", "That picture is gone."));
        return ResponseEntity.ok()
                .cacheControl(ON_THE_PHONE)
                .contentType(MediaType.IMAGE_JPEG)
                .body(image);
    }
}
