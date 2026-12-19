package com.heroweight.identity.account;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** The picture a player is shown by. It is never changed: a new picture is a new row with a new id. */
@Entity
@Table(name = "profile_picture")
public class ProfilePicture extends AssignedIdEntity {

    private UUID userId;
    private byte[] image;
    private Instant createdAt;

    protected ProfilePicture() {}

    ProfilePicture(UUID id, UUID userId, byte[] image, Instant now) {
        super(id);
        this.userId = userId;
        this.image = image;
        this.createdAt = now;
    }

    public byte[] getImage() {
        return image;
    }
}
