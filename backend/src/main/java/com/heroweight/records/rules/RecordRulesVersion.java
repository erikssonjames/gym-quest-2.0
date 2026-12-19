package com.heroweight.records.rules;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One version of the record rules, as a migration stored it. The service only reads these rows. */
@Entity
@Table(name = "record_rules")
public class RecordRulesVersion {

    @Id
    private Integer version;

    @JdbcTypeCode(SqlTypes.JSON)
    private String rules;

    protected RecordRulesVersion() {}

    public int getVersion() {
        return version;
    }

    /** The rules as JSON; {@link RecordRules#fromJson} reads it. */
    public String getRules() {
        return rules;
    }
}
