package com.heroweight.notifications.push;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PushDeviceRepository extends JpaRepository<PushDevice, UUID> {

    /** A player's phones, the one heard from last first. */
    List<PushDevice> findByUserIdOrderByUpdatedAtDesc(UUID userId);

    Optional<PushDevice> findByToken(String token);

    @Modifying
    @Query("delete from PushDevice d where d.userId = :userId")
    void deleteByUserId(UUID userId);
}
