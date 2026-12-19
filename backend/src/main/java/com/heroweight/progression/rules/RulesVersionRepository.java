package com.heroweight.progression.rules;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RulesVersionRepository extends JpaRepository<RulesVersion, Integer> {

    Optional<RulesVersion> findFirstByOrderByVersionDesc();
}
