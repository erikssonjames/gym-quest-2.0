package com.heroweight.progression.ledger;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SkillProgressRepository extends JpaRepository<SkillProgress, UUID> {

    List<SkillProgress> findByUserId(UUID userId);

    @Modifying
    @Query("delete from SkillProgress s where s.userId = :userId")
    void deleteByUserId(UUID userId);
}
