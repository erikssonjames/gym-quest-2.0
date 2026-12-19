package com.heroweight.social.feed;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WithheldRepository extends JpaRepository<Withheld, UUID> {

    @Modifying
    @Query("delete from Withheld w where w.userId = :userId")
    void deleteByUserId(UUID userId);
}
