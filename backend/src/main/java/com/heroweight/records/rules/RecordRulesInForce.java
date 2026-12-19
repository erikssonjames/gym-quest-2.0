package com.heroweight.records.rules;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The record rules in force right now: the newest version in {@code record_rules}. They are read
 * once and kept, because new rules only arrive with a migration, and a migration only runs when
 * the service starts.
 */
@Service
public class RecordRulesInForce {

    private final RecordRulesVersionRepository versions;
    private volatile RecordRules current;

    RecordRulesInForce(RecordRulesVersionRepository versions) {
        this.versions = versions;
    }

    @Transactional(readOnly = true)
    public RecordRules get() {
        RecordRules loaded = current;
        if (loaded == null) {
            loaded = versions
                    .findFirstByOrderByVersionDesc()
                    .map(newest -> RecordRules.fromJson(newest.getRules()))
                    .orElseThrow(() -> new IllegalStateException("record_rules is empty."));
            current = loaded;
        }
        return loaded;
    }
}
