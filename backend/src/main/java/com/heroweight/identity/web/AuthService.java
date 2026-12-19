package com.heroweight.identity.web;

import com.heroweight.identity.AccountRestored;
import com.heroweight.identity.Role;
import com.heroweight.identity.account.Consents;
import com.heroweight.identity.account.EmailCodes;
import com.heroweight.identity.account.Passwords;
import com.heroweight.identity.account.ProfilePictures;
import com.heroweight.identity.account.SocialLogin;
import com.heroweight.identity.account.SocialLoginRepository;
import com.heroweight.identity.account.SocialProvider;
import com.heroweight.identity.account.UserAccount;
import com.heroweight.identity.account.UserAccountRepository;
import com.heroweight.identity.config.IdentityProperties;
import com.heroweight.identity.session.AccessTokens;
import com.heroweight.identity.session.AccessTokens.AccessToken;
import com.heroweight.identity.session.SessionService;
import com.heroweight.identity.social.SocialTokenVerifier;
import com.heroweight.identity.social.SocialTokenVerifier.SocialIdentity;
import com.heroweight.identity.web.AuthDtos.AuthResponse;
import com.heroweight.identity.web.AuthDtos.MeResponse;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.Ids;
import com.heroweight.platform.LogKeys;
import com.heroweight.platform.Wording;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Everything that ends with the caller holding tokens, or that works without any: sign-up, sign-in, refresh, reset. */
@Service
class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserAccountRepository users;
    private final SocialLoginRepository socialLogins;
    private final Passwords passwords;
    private final EmailCodes emailCodes;
    private final Consents consents;
    private final ProfilePictures pictures;
    private final SessionService sessions;
    private final AccessTokens accessTokens;
    private final SocialTokenVerifier socialTokens;
    private final IdentityProperties properties;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    AuthService(
            UserAccountRepository users,
            SocialLoginRepository socialLogins,
            Passwords passwords,
            EmailCodes emailCodes,
            Consents consents,
            ProfilePictures pictures,
            SessionService sessions,
            AccessTokens accessTokens,
            SocialTokenVerifier socialTokens,
            IdentityProperties properties,
            ApplicationEventPublisher events,
            Clock clock) {
        this.users = users;
        this.socialLogins = socialLogins;
        this.passwords = passwords;
        this.emailCodes = emailCodes;
        this.consents = consents;
        this.pictures = pictures;
        this.sessions = sessions;
        this.accessTokens = accessTokens;
        this.socialTokens = socialTokens;
        this.properties = properties;
        this.events = events;
        this.clock = clock;
    }

    /**
     * First half of signing up: emails a code to the address. Nothing else happens, and no account
     * exists, until that code comes back through {@link #completeSignUp}. So an account can only be
     * created by someone who reads the address's mail. Somebody too young is told so here, before
     * a code is sent to an address we would then have no reason to know.
     */
    @Transactional
    void startSignUp(String rawEmail, LocalDate birthDate) {
        consents.checkAge(birthDate);
        String email = UserAccount.normalizeEmail(rawEmail);
        if (users.findByEmail(email).isPresent()) {
            throw emailTaken();
        }
        if (!emailCodes.sendSignUpCode(email)) {
            throw EmailCodes.sentRecently();
        }
    }

    /**
     * Second half of signing up: with the emailed code, creates the account with this password and
     * signs it in. Throws {@code email_taken} when the address already has an account. A wrong code is
     * counted even though this throws, so the transaction commits on an ApiException: the age and the
     * terms are therefore checked before the code is looked at, and nothing is changed until then.
     */
    @Transactional(noRollbackFor = ApiException.class)
    AuthResponse completeSignUp(
            String rawEmail, String code, String password, LocalDate birthDate, String termsVersion, String deviceName) {
        String email = UserAccount.normalizeEmail(rawEmail);
        if (users.findByEmail(email).isPresent()) {
            throw emailTaken();
        }
        consents.checkAge(birthDate);
        consents.checkTerms(termsVersion);
        String passwordHash = passwords.hash(password);
        emailCodes.redeemSignUpCode(email, code);

        Instant now = clock.instant();
        UserAccount user = new UserAccount(Ids.newId(), email, now);
        user.setPasswordHash(passwordHash, now);
        consents.record(user, birthDate, termsVersion);
        users.saveAndFlush(user);
        log.atInfo().addKeyValue(LogKeys.USER_ID, user.getId()).log("account registered");
        return signIn(user, deviceName);
    }

    /** A wrong password is counted even though this throws, so the transaction commits on an ApiException. */
    @Transactional(noRollbackFor = ApiException.class)
    AuthResponse login(String rawEmail, String password, String deviceName) {
        Instant now = clock.instant();
        Optional<UserAccount> found = users.findByEmail(UserAccount.normalizeEmail(rawEmail));
        if (found.isEmpty()) {
            passwords.matches(password, null);
            throw invalidCredentials();
        }
        UserAccount user = found.get();
        if (user.isLocked(now)) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "account_locked",
                    "Too many wrong passwords. Wait a few minutes, or reset your password.");
        }
        if (!passwords.matches(password, user.getPasswordHash())) {
            user.recordFailedLogin(now, properties.maxFailedLogins(), properties.loginLockDuration());
            throw invalidCredentials();
        }
        user.recordSuccessfulLogin();
        if (passwords.needsRehash(user.getPasswordHash())) {
            user.setPasswordHash(passwords.hash(password), now);
        }
        return signIn(user, deviceName);
    }

    /**
     * Signs in with a Google or Apple ID token: the account already tied to that identity, else the
     * account with the same email if the provider vouches for the address, else a new account. A
     * new account needs what every sign-up needs, the person's age and their agreement to the terms:
     * without them the answer is {@code sign_up_details_required}, and the app asks and comes again.
     */
    @Transactional
    AuthResponse socialSignIn(
            SocialProvider provider,
            String idToken,
            String nonce,
            String displayName,
            LocalDate birthDate,
            String termsVersion,
            String deviceName) {
        SocialIdentity identity = socialTokens.verify(provider, idToken, nonce);
        Instant now = clock.instant();

        Optional<UserAccount> linked = socialLogins
                .findByProviderAndSubject(provider, identity.subject())
                .flatMap(login -> users.findById(login.getUserId()));
        if (linked.isPresent()) {
            return signIn(linked.get(), deviceName);
        }

        String claimed = identity.email() == null ? null : UserAccount.normalizeEmail(identity.email());
        UserAccount user = claimed == null ? null : users.findByEmail(claimed).orElse(null);
        if (user != null) {
            // The address on an account is proven. Only a provider that vouches for it opens that account.
            if (!identity.emailVerified()) {
                throw emailTaken();
            }
        } else {
            if (birthDate == null || termsVersion == null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "sign_up_details_required",
                        "You are new here. Tell us your date of birth and agree to the terms to create an account.");
            }
            // An address the provider does not vouch for is not put on the account: nobody has proven it.
            user = new UserAccount(Ids.newId(), identity.emailVerified() ? claimed : null, now);
            consents.record(user, birthDate, termsVersion);
            String name = displayName != null && !displayName.isBlank() ? displayName : identity.name();
            // A name nobody may go by is left out. The person picks one in the app.
            if (name != null && !name.isBlank() && !Wording.isRefused(name)) {
                user.setDisplayName(ProfileService.cleanDisplayName(name), now);
            }
            users.saveAndFlush(user);
            log.atInfo()
                    .addKeyValue(LogKeys.USER_ID, user.getId())
                    .addKeyValue("provider", provider)
                    .log("account registered");
        }
        socialLogins.save(new SocialLogin(Ids.newId(), user.getId(), provider, identity.subject(), claimed, now));
        return signIn(user, deviceName);
    }

    /** Commits when the refresh token is refused, because refusing a reused token also ends its session. */
    @Transactional(noRollbackFor = ApiException.class)
    AuthResponse refresh(String refreshToken) {
        SessionService.Issued issued = sessions.rotate(refreshToken);
        UserAccount user = users.findById(issued.session().getUserId())
                .filter(account -> !account.isDeletionRequested())
                .orElseThrow(SessionService::invalid);
        return tokens(user, issued, false);
    }

    @Transactional
    void logout(String refreshToken) {
        sessions.revokeByRefreshToken(refreshToken);
    }

    /** Says nothing about whether the address has an account: the caller gets the same answer either way. */
    @Transactional
    void requestPasswordReset(String rawEmail) {
        users.findByEmail(UserAccount.normalizeEmail(rawEmail)).ifPresent(emailCodes::sendPasswordResetCode);
    }

    /** A wrong code is counted even though this throws, so the transaction commits on an ApiException. */
    @Transactional(noRollbackFor = ApiException.class)
    void confirmPasswordReset(String rawEmail, String code, String newPassword) {
        UserAccount user =
                users.findByEmail(UserAccount.normalizeEmail(rawEmail)).orElseThrow(EmailCodes::invalid);
        String hash = passwords.hash(newPassword);
        emailCodes.redeemPasswordResetCode(user, code);

        user.setPasswordHash(hash, clock.instant());
        sessions.revokeAll(user.getId());
        log.atInfo().addKeyValue(LogKeys.USER_ID, user.getId()).log("password reset");
    }

    private AuthResponse signIn(UserAccount user, String deviceName) {
        boolean restored = user.restore(clock.instant());
        if (restored) {
            events.publishEvent(new AccountRestored(user.getId()));
            log.atInfo().addKeyValue(LogKeys.USER_ID, user.getId()).log("account deletion cancelled by sign-in");
        }
        return tokens(user, sessions.open(user.getId(), blankToNull(deviceName)), restored);
    }

    private AuthResponse tokens(UserAccount user, SessionService.Issued issued, boolean restored) {
        // The first admins are named in configuration; this is where that takes effect.
        if (user.getEmail() != null
                && properties.adminEmails().contains(user.getEmail())
                && user.grant(Role.ADMIN, clock.instant())) {
            log.atInfo().addKeyValue(LogKeys.USER_ID, user.getId()).log("admin role granted from configuration");
        }
        AccessToken access =
                accessTokens.issue(user.getId(), issued.session().getId(), user.getRoles(), user.isBanned());
        return new AuthResponse(
                access.value(), access.expiresAt(), issued.refreshToken(), me(user), restored);
    }

    MeResponse me(UserAccount user) {
        List<SocialProvider> providers = socialLogins.findByUserId(user.getId()).stream()
                .map(SocialLogin::getProvider)
                .distinct()
                .sorted()
                .toList();
        return new MeResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getDisplayName(),
                pictures.faceOf(user),
                user.getRoles().stream().sorted().toList(),
                user.hasPassword(),
                providers,
                user.isBanned(),
                user.getTimeZone(),
                user.isAgeConfirmed(),
                consents.termsAccepted(user),
                user.getBodyweightKg(),
                user.getCreatedAt());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "Wrong email or password.");
    }

    static ApiException emailTaken() {
        return new ApiException(
                HttpStatus.CONFLICT, "email_taken", "There is already an account with that email. Sign in instead.");
    }
}
