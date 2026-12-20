package com.heroweight.coach.draft;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CoachConsentRepository extends JpaRepository<CoachConsent, UUID> {}
