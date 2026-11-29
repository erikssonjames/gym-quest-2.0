package com.gymquest.records.rules;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecordRulesVersionRepository extends JpaRepository<RecordRulesVersion, Integer> {

    Optional<RecordRulesVersion> findFirstByOrderByVersionDesc();
}
