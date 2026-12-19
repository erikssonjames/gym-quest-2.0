package com.heroweight.identity.account;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PendingSignUpRepository extends JpaRepository<PendingSignUp, UUID> {

    /** {@code email} must already be normalised with {@link UserAccount#normalizeEmail}. */
    Optional<PendingSignUp> findByEmail(String email);

    /** Locks the row, so the same code entered twice at once creates one account, not two. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PendingSignUp p where p.email = :email")
    Optional<PendingSignUp> findForUpdate(String email);

    @Modifying
    @Query("delete from PendingSignUp p where p.expiresAt < :now")
    int deleteExpired(Instant now);
}
