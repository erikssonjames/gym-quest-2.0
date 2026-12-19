package com.heroweight.progression.rules;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The rules the game runs on right now: the newest version in {@code progression_rules}. They are
 * read once and kept, because new rules only arrive with a migration, and a migration only runs
 * when the service starts.
 */
@Service
public class RulesInForce {

    /** The rules, their version, and the two level curves they describe. */
    public record Current(int version, Rules rules, LevelCurve overallCurve, LevelCurve skillCurve) {}

    private final RulesVersionRepository versions;
    private volatile Current current;

    RulesInForce(RulesVersionRepository versions) {
        this.versions = versions;
    }

    @Transactional(readOnly = true)
    public Current get() {
        Current loaded = current;
        if (loaded == null) {
            RulesVersion newest = versions
                    .findFirstByOrderByVersionDesc()
                    .orElseThrow(() -> new IllegalStateException("progression_rules is empty."));
            Rules rules = Rules.fromJson(newest.getRules());
            loaded = new Current(
                    newest.getVersion(),
                    rules,
                    new LevelCurve(rules.overallCurve()),
                    new LevelCurve(rules.skillCurve()));
            current = loaded;
        }
        return loaded;
    }
}
