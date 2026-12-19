package com.heroweight.quests.rules;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The quest rules in force right now: the newest version in {@code quest_rules}. They are read
 * once and kept, because new rules only arrive with a migration, and a migration only runs when
 * the service starts.
 */
@Service
public class QuestRulesInForce {

    private final QuestRulesVersionRepository versions;
    private volatile QuestRules current;

    QuestRulesInForce(QuestRulesVersionRepository versions) {
        this.versions = versions;
    }

    @Transactional(readOnly = true)
    public QuestRules get() {
        QuestRules loaded = current;
        if (loaded == null) {
            loaded = versions
                    .findFirstByOrderByVersionDesc()
                    .map(newest -> QuestRules.fromJson(newest.getRules()))
                    .orElseThrow(() -> new IllegalStateException("quest_rules is empty."));
            current = loaded;
        }
        return loaded;
    }
}
