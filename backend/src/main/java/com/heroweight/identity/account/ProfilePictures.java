package com.heroweight.identity.account;

import com.heroweight.identity.AppearancePolicy.Choice;
import com.heroweight.identity.AppearancePolicy;
import com.heroweight.identity.Face;
import com.heroweight.platform.IdLocks;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The pictures players are shown by. They are kept in the database and not in the object store:
 * each is a few tens of kilobytes, it belongs to the account alone, and it has to be gone when the
 * account is ({@code docs/decisions/0039}).
 */
@Service
public class ProfilePictures {

    private final ProfilePictureRepository pictures;
    private final IdLocks locks;
    private final Clock clock;

    private final AppearancePolicy policy;

    // Membership also uses UserDirectory. Resolve the policy only when reading or changing looks.
    ProfilePictures(ProfilePictureRepository pictures, IdLocks locks, Clock clock, @Lazy AppearancePolicy policy) {
        this.policy = policy;
        this.pictures = pictures;
        this.locks = locks;
        this.clock = clock;
    }

    /**
     * Puts a picture in the place of the one there was.
     *
     * @param image what {@link PictureScaler} made of the upload
     */
    @Transactional
    public void replace(UUID userId, byte[] image) {
        locks.lock(userId);
        pictures.deleteByUserId(userId);
        // Not Ids.newId(): whoever knows the id can read the picture, so it must not be guessed from the time.
        pictures.saveAndFlush(new ProfilePicture(UUID.randomUUID(), userId, image, clock.instant()));
    }

    /** Takes the picture down. Returns its id, or nothing when there was none. */
    @Transactional
    public Optional<UUID> remove(UUID userId) {
        locks.lock(userId);
        Optional<UUID> id = pictures.findIdOf(userId);
        if (id.isPresent()) {
            pictures.deleteByUserId(userId);
        }
        return id;
    }

    /** The picture behind a public address. */
    @Transactional(readOnly = true)
    public Optional<byte[]> read(UUID pictureId) {
        return pictures.findById(pictureId).map(ProfilePicture::getImage);
    }

    public void choose(UserAccount account, String avatar, String card, Instant now) {
        Choice free = policy.validate(account.getId(), new Choice(avatar, card));
        account.setLooks(avatar, card, free.avatar() != null, free.cardStyle() != null, now);
    }

    /** What these accounts are shown by. */
    @Transactional(readOnly = true)
    public Map<UUID, Face> facesOf(Collection<UserAccount> accounts) {
        Map<UUID, UUID> pictureOf = new HashMap<>();
        if (!accounts.isEmpty()) {
            pictures.findIdsOf(accounts.stream().map(UserAccount::getId).toList())
                    .forEach(owned -> pictureOf.put(owned.getUserId(), owned.getId()));
        }
        Map<UUID, Face> faces = new HashMap<>();
        Map<UUID, Choice> choices = new HashMap<>();
        accounts.forEach(a -> choices.put(a.getId(), new Choice(a.getAvatar(), a.getCardStyle())));
        Map<UUID, Choice> visible = policy.visible(choices);
        for (UserAccount account : accounts) {
            UUID id = account.getId();
            Choice choice = visible.get(id);
            faces.put(id, new Face(
                    choice.avatar() == null ? account.getFreeAvatar() : choice.avatar(),
                    pictureOf.get(id),
                    choice.cardStyle() == null ? account.getFreeCardStyle() : choice.cardStyle()));
        }
        return faces;
    }

    /** What one account is shown by. */
    @Transactional(readOnly = true)
    public Face faceOf(UserAccount account) {
        return facesOf(List.of(account)).get(account.getId());
    }
}
