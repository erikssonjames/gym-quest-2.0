package com.heroweight.coach.draft;

import com.heroweight.coach.ai.Brief;
import com.heroweight.coach.ai.Coach;
import com.heroweight.coach.ai.CoachFailure;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Asks the AI for one draft and writes down what came of it. No transaction, and so no database
 * connection, is open while the AI works.
 */
@Component
class DraftBuilder {

    private static final Logger log = LoggerFactory.getLogger(DraftBuilder.class);

    private final Coach coach;
    private final CoachDraftRepository drafts;
    private final TransactionTemplate transaction;
    private final MeterRegistry metrics;
    private final Clock clock;

    DraftBuilder(
            Coach coach,
            CoachDraftRepository drafts,
            TransactionTemplate transaction,
            MeterRegistry metrics,
            Clock clock) {
        this.coach = coach;
        this.drafts = drafts;
        this.transaction = transaction;
        this.metrics = metrics;
        this.clock = clock;
    }

    void build(UUID id, Brief brief) {
        try {
            Coach.Answer answer = coach.suggest(brief);
            count(answer);
            Optional<Proposal> proposal = ProposalCheck.check(answer.suggestion(), brief.choices());
            finish(id, draft -> {
                draft.answeredBy(answer);
                proposal.ifPresentOrElse(
                        checked -> draft.ready(checked, clock.instant()),
                        () -> draft.fail(DraftProblem.DECLINED, clock.instant()));
            });
            log.atInfo()
                    .addKeyValue("draftId", id)
                    .addKeyValue("model", answer.model())
                    .addKeyValue("inputTokens", answer.inputTokens())
                    .addKeyValue("outputTokens", answer.outputTokens())
                    .addKeyValue("usable", proposal.isPresent())
                    .log("workout built");
            countDraft(proposal.isPresent() ? "ready" : "declined");
        } catch (CoachFailure e) {
            DraftProblem problem =
                    e.reason() == CoachFailure.Reason.DECLINED ? DraftProblem.DECLINED : DraftProblem.NO_ANSWER;
            finish(id, draft -> draft.fail(problem, clock.instant()));
            (e.needsLook() ? log.atError().setCause(e) : log.atWarn())
                    .addKeyValue("draftId", id)
                    .addKeyValue("reason", e.getMessage())
                    .log("workout not built");
            countDraft(problem.name().toLowerCase());
        } catch (RuntimeException e) {
            finish(id, draft -> draft.fail(DraftProblem.NO_ANSWER, clock.instant()));
            countDraft("no_answer");
            throw e; // logged by AfterCommit
        }
    }

    /**
     * Writes the outcome, if the draft is still waiting for one. It is not when its player took their
     * consent back or the account was erased in the meantime.
     */
    private void finish(UUID id, Consumer<CoachDraft> outcome) {
        transaction.executeWithoutResult(status -> drafts.findById(id)
                .filter(draft -> draft.getStatus() == DraftStatus.WORKING)
                .ifPresent(draft -> {
                    outcome.accept(draft);
                    drafts.save(draft);
                }));
    }

    private void countDraft(String outcome) {
        metrics.counter("heroweight.coach.drafts", "outcome", outcome).increment();
    }

    private void count(Coach.Answer answer) {
        metrics.counter("heroweight.coach.tokens", "direction", "input").increment(answer.inputTokens());
        metrics.counter("heroweight.coach.tokens", "direction", "output").increment(answer.outputTokens());
    }
}
