package com.heroweight.identity;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * What a player is shown by next to their name: a picture of their own, or one of the app's drawn
 * avatars. Like the name it is everybody's to see, and it is asked for when the player is shown.
 */
@Schema(name = "Face", description = "What a player is shown by: their picture, or else an avatar the app draws.")
public record Face(
        @Schema(
                        description = "The avatar the player chose, by its name. Missing while they have chosen "
                                + "none; the app then picks one by the player's id.")
                String avatar,
        @Schema(
                        description = "Their picture, to be read from `/api/v1/pictures/{pictureId}`. A new picture "
                                + "has a new id. Missing without one.")
                UUID pictureId,
        String cardStyle) {

    /** Somebody who has said nothing about how they want to be shown. */
    public static final Face NONE = new Face(null, null, null);
}
