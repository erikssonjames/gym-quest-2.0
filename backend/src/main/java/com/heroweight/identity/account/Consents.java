package com.heroweight.identity.account;

import com.heroweight.platform.ApiException;
import com.heroweight.platform.HeroWeightProperties;
import com.heroweight.platform.LegalDocuments;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * What a person has to say before they have an account: how old they are, and that they agree to
 * the terms in force. See {@code docs/decisions/0034}.
 *
 * <p>The birth date is asked for, checked and thrown away. What is kept is that the person was old
 * enough ({@code age_confirmed_at}), because that is all the game needs to know.
 */
@Service
public class Consents {

    // The day it already is in the place on Earth where the day begins first. Somebody who turns
    // sixteen today, where they live, is not told to come back tomorrow.
    private static final ZoneOffset EARLIEST_DAY = ZoneOffset.ofHours(14);

    private final HeroWeightProperties.Legal legal;
    private final Clock clock;

    Consents(HeroWeightProperties properties, Clock clock) {
        this.legal = properties.legal();
        this.clock = clock;
    }

    /** Refuses a person who is younger than the minimum age, with {@code too_young}. */
    public void checkAge(LocalDate birthDate) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), EARLIEST_DAY);
        if (birthDate.isAfter(today) || Period.between(birthDate, today).getYears() < legal.minimumAge()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "too_young",
                    "You have to be %d or older to have a HeroWeight account.".formatted(legal.minimumAge()));
        }
    }

    /**
     * Refuses an agreement to any terms but the ones in force, with {@code terms_changed}: the
     * person read another document than the one they would be held to.
     */
    public void checkTerms(String version) {
        if (!LegalDocuments.TERMS_VERSION.equals(version)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "terms_changed",
                    "The terms have changed since you opened them. Read them again and agree to continue.");
        }
    }

    /** Checks both and writes them on the account. Throws before it changes anything. */
    public void record(UserAccount account, LocalDate birthDate, String termsVersion) {
        if (!account.isAgeConfirmed()) {
            if (birthDate == null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "birth_date_required", "Enter your date of birth to continue.");
            }
            checkAge(birthDate);
        }
        checkTerms(termsVersion);
        Instant now = clock.instant();
        account.confirmAge(now);
        account.acceptTerms(termsVersion, now);
    }

    /** Whether the account has agreed to the terms in force. */
    public boolean termsAccepted(UserAccount account) {
        return LegalDocuments.TERMS_VERSION.equals(account.getTermsVersion());
    }
}
