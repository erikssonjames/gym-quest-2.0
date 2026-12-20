package com.heroweight.coach.draft;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.coach.ai.Goal;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** What the clean-up does to drafts that were lost and to text that has been kept long enough. */
@ApiIntegrationTest
class CoachCleanUpTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    CoachDraftRepository drafts;

    @Autowired
    CoachDesk desk;

    @Autowired
    CoachCleanUpJob job;

    @Test
    void aLostDraftGivesItsTryBackAndOldTextIsRemoved() {
        UUID userId = UUID.fromString(new TestApi(port, mailer).register(newEmail()).userId());
        Instant now = Instant.now();
        UUID lost = draft(userId, now.minus(Duration.ofMinutes(6)), false);
        UUID underWay = draft(userId, now.minus(Duration.ofMinutes(1)), false);
        UUID recent = draft(userId, now.minus(Duration.ofDays(29)), true);
        UUID old = draft(userId, now.minus(Duration.ofDays(31)), true);
        assertThat(desk.stateOf(userId).triesLeft()).isZero();

        job.run();

        assertThat(drafts.findById(lost).orElseThrow().getStatus()).isEqualTo(DraftStatus.FAILED);
        assertThat(drafts.findById(lost).orElseThrow().getProblem()).isEqualTo(DraftProblem.NO_ANSWER);
        assertThat(drafts.findById(underWay).orElseThrow().getStatus()).isEqualTo(DraftStatus.WORKING);
        assertThat(drafts.findById(recent).orElseThrow().proposal()).isNotNull();
        assertThat(drafts.findById(old).orElseThrow().proposal()).isNull();
        // The old one is empty and still counts as used.
        assertThat(desk.stateOf(userId).triesLeft()).isZero();
        assertThat(drafts.countFree(userId)).isEqualTo(3);
    }

    private UUID draft(UUID userId, Instant createdAt, boolean ready) {
        DraftRequest request = new DraftRequest(Goal.GENERAL, 45, List.of(), "something", null);
        CoachDraft draft = new CoachDraft(Ids.newId(), userId, false, request, createdAt);
        if (ready) {
            draft.ready(new Proposal("Push day", "", List.of()), createdAt);
        }
        return drafts.save(draft).getId();
    }
}
