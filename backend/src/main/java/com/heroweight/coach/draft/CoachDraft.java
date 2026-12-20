package com.heroweight.coach.draft;

import com.heroweight.coach.ai.Coach;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.json.JsonMapper;

/**
 * One workout a player asked the AI for. What was asked and what came of it is removed after a while;
 * the row stays, because the tries are counted from these rows.
 */
@Entity
@Table(name = "coach_draft")
public class CoachDraft extends AssignedIdEntity {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private UUID userId;

    /** Whether it is one of the tries that come with Plus or Plus Max. Otherwise it is one of the free tries. */
    private boolean asMember;

    @Enumerated(EnumType.STRING)
    private DraftStatus status;

    @Enumerated(EnumType.STRING)
    private DraftProblem problem;

    /** The {@link DraftRequest} as JSON, until it is removed. */
    @JdbcTypeCode(SqlTypes.JSON)
    private String request;

    /** The {@link Proposal} as JSON, until it is removed. */
    @JdbcTypeCode(SqlTypes.JSON)
    private String proposal;

    private String model;
    private Long inputTokens;
    private Long outputTokens;
    private Instant createdAt;
    private Instant finishedAt;

    protected CoachDraft() {}

    CoachDraft(UUID id, UUID userId, boolean asMember, DraftRequest request, Instant now) {
        super(id);
        this.userId = userId;
        this.asMember = asMember;
        this.status = DraftStatus.WORKING;
        this.request = JSON.writeValueAsString(request);
        this.createdAt = now;
    }

    void ready(Proposal result, Instant now) {
        this.status = DraftStatus.READY;
        this.proposal = JSON.writeValueAsString(result);
        this.finishedAt = now;
    }

    void fail(DraftProblem why, Instant now) {
        this.status = DraftStatus.FAILED;
        this.problem = why;
        this.finishedAt = now;
    }

    /** What the answer cost, whether or not it was of use. */
    void answeredBy(Coach.Answer answer) {
        this.model = answer.model();
        this.inputTokens = answer.inputTokens();
        this.outputTokens = answer.outputTokens();
    }

    void removeText() {
        this.request = null;
        this.proposal = null;
    }

    UUID getUserId() {
        return userId;
    }

    public DraftStatus getStatus() {
        return status;
    }

    public DraftProblem getProblem() {
        return problem;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** What was asked for, or null when it has been removed. */
    public DraftRequest request() {
        return request == null ? null : JSON.readValue(request, DraftRequest.class);
    }

    /** The workout, or null when there is none or it has been removed. */
    public Proposal proposal() {
        return proposal == null ? null : JSON.readValue(proposal, Proposal.class);
    }
}
