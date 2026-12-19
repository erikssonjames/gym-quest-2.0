package com.heroweight.identity.account;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface EmailCodeRepository extends JpaRepository<EmailCode, UUID> {

    Optional<EmailCode> findByUserIdAndPurpose(UUID userId, EmailCodePurpose purpose);

    @Modifying
    @Query("delete from EmailCode c where c.expiresAt < :now")
    int deleteExpired(Instant now);
}
