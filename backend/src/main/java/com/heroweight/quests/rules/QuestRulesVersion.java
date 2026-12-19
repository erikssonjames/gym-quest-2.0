package com.heroweight.quests.rules;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One version of the quest rules, as a migration stored it. The service only reads these rows. */
@Entity
@Table(name = "quest_rules")
public class QuestRulesVersion {

    @Id
    private Integer version;

    @JdbcTypeCode(SqlTypes.JSON)
    private String rules;

    protected QuestRulesVersion() {}

    public int getVersion() {
        return version;
    }

    /** The rules as JSON; {@link QuestRules#fromJson} reads it. */
    public String getRules() {
        return rules;
    }
}
