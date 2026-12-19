package com.heroweight.identity.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialLoginRepository extends JpaRepository<SocialLogin, UUID> {

    Optional<SocialLogin> findByProviderAndSubject(SocialProvider provider, String subject);

    List<SocialLogin> findByUserId(UUID userId);
}
