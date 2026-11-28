package com.gymquest.progression.ledger;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerProgressRepository extends JpaRepository<PlayerProgress, UUID> {}
