package com.gymquest.moderation.sanction;

import com.gymquest.moderation.SanctionKind;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SanctionRepository extends JpaRepository<Sanction, UUID> {

    /** Everything that was ever done about a player, the latest first. */
    List<Sanction> findByUserIdOrderByImposedAtDescIdDesc(UUID userId);

    boolean existsByWorkoutId(UUID workoutId);

    /** Whether the player is under a sanction of this kind right now. */
    boolean existsByUserIdAndKindAndLiftedAtIsNull(UUID userId, SanctionKind kind);

    @Modifying
    @Query("delete from Sanction s where s.userId = :userId")
    void deleteByUserId(UUID userId);
}
