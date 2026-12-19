package com.heroweight.quests.rules;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestRulesVersionRepository extends JpaRepository<QuestRulesVersion, Integer> {

    Optional<QuestRulesVersion> findFirstByOrderByVersionDesc();
}
