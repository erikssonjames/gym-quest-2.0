package com.heroweight.integrity.rules;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One version of the integrity rules, as a migration stored it. The service only reads these rows. */
@Entity
@Table(name = "integrity_rules")
public class IntegrityRulesVersion {

    @Id
    private Integer version;

    @JdbcTypeCode(SqlTypes.JSON)
    private String rules;

    protected IntegrityRulesVersion() {}

    public int getVersion() {
        return version;
    }

    /** The rules as JSON; {@link IntegrityRules#fromJson} reads it. */
    public String getRules() {
        return rules;
    }
}
