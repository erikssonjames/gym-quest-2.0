package com.heroweight.integrity.rules;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrityRulesVersionRepository extends JpaRepository<IntegrityRulesVersion, Integer> {

    Optional<IntegrityRulesVersion> findFirstByOrderByVersionDesc();
}
