package com.heroweight.integrity.rules;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The integrity rules in force right now: the newest version in {@code integrity_rules}. They are
 * read once and kept, because new rules only arrive with a migration, and a migration only runs
 * when the service starts.
 */
@Service
public class IntegrityRulesInForce {

    public record Current(int version, IntegrityRules rules) {}

    private final IntegrityRulesVersionRepository versions;
    private volatile Current current;

    IntegrityRulesInForce(IntegrityRulesVersionRepository versions) {
        this.versions = versions;
    }

    @Transactional(readOnly = true)
    public Current get() {
        Current loaded = current;
        if (loaded == null) {
            IntegrityRulesVersion newest = versions
                    .findFirstByOrderByVersionDesc()
                    .orElseThrow(() -> new IllegalStateException("integrity_rules is empty."));
            loaded = new Current(newest.getVersion(), IntegrityRules.fromJson(newest.getRules()));
            current = loaded;
        }
        return loaded;
    }
}
