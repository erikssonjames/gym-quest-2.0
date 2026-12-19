package com.heroweight.moderation.sanction;

import com.heroweight.moderation.SanctionKind;
import java.util.Collection;
import java.util.List;
import java.util.Set;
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

    /** The players who are under a sanction of one of these kinds right now. */
    @Query("select distinct s.userId from Sanction s where s.kind in :kinds and s.liftedAt is null")
    Set<UUID> findUserIdsUnder(Collection<SanctionKind> kinds);

    @Modifying
    @Query("delete from Sanction s where s.userId = :userId")
    void deleteByUserId(UUID userId);
}
