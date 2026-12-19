package com.heroweight.identity.account;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProfilePictureRepository extends JpaRepository<ProfilePicture, UUID> {

    /** Whose picture is which, without the picture itself. */
    interface Owned {
        UUID getUserId();

        UUID getId();
    }

    @Query("select p.userId as userId, p.id as id from ProfilePicture p where p.userId in :userIds")
    List<Owned> findIdsOf(Collection<UUID> userIds);

    @Query("select p.id from ProfilePicture p where p.userId = :userId")
    Optional<UUID> findIdOf(UUID userId);

    @Modifying
    @Query("delete from ProfilePicture p where p.userId = :userId")
    void deleteByUserId(UUID userId);
}
