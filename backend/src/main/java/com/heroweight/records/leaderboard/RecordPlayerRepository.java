package com.heroweight.records.leaderboard;

import com.heroweight.records.Division;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RecordPlayerRepository extends JpaRepository<RecordPlayer, UUID> {

    /** The players who compete in this division. */
    @Query("select p.id from RecordPlayer p where p.division = :division")
    Set<UUID> findIdsByDivision(Division division);
}
