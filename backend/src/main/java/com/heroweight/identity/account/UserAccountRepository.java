package com.heroweight.identity.account;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    /** {@code email} must already be normalised with {@link UserAccount#normalizeEmail}. */
    Optional<UserAccount> findByEmail(String email);

    boolean existsByUsername(String username);

    /** Accounts whose username starts like this, in the order of their names. */
    List<UserAccount> findByUsernameStartingWithOrderByUsername(String prefix, Limit limit);

    List<UserAccount> findByPurgeAfterLessThanEqual(Instant now);
}
