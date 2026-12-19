package com.heroweight.quests.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.quests.play.Quests;
import com.heroweight.quests.web.QuestDtos.BoardResponse;
import com.heroweight.quests.web.QuestDtos.QuestResponse;
import com.heroweight.quests.web.QuestDtos.SubmitRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in player's quests: where they stand, claiming a reward, and handing in a video. */
@RestController
@RequestMapping("/api/v1/quests")
@Tag(name = "quests")
@SecurityRequirement(name = "accessToken")
class QuestController {

    private final Quests quests;

    QuestController(Quests quests) {
        this.quests = quests;
    }

    @GetMapping
    @Operation(
            operationId = "getQuests",
            summary = "The player's quests and streak",
            description = "A finished workout counts a moment after it was stored, so its progress can be "
                    + "missing from an answer given right after the workout was sent. A day and a week begin at "
                    + "midnight in the time zone on the player's account.")
    BoardResponse board(@AuthenticationPrincipal CurrentUser caller) {
        return BoardResponse.of(quests.board(caller.userId()));
    }

    @PutMapping("/{questId}/claim")
    @Operation(
            operationId = "claimQuest",
            summary = "Claim the reward of a quest that is done",
            description = "The XP is paid a moment later. Claiming again changes nothing. `quest_not_done` while "
                    + "it is not done, `claim_expired` when its day or week ended too long ago, `quest_locked` "
                    + "when the quest before it has not been claimed.")
    QuestResponse claim(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable String questId,
            @Parameter(
                            description = "The `period` of a daily or weekly quest, as the board gave it. Left out "
                                    + "for a quest that is done once.")
                    @RequestParam(required = false)
                    LocalDate period) {
        return QuestResponse.of(quests.claim(caller.userId(), questId, period));
    }

    @PutMapping("/{questId}/submissions/{submissionId}")
    @Operation(
            operationId = "submitQuestVideo",
            summary = "Hand in a video as proof of a skill quest",
            description = "The phone names the submission (UUIDv7), so sending it again changes nothing. The video "
                    + "must be the player's own and have passed its check: `video_not_ready`. One video per quest "
                    + "waits at a time: `already_submitted`. A reviewer decides; accepted, the quest can be "
                    + "claimed, turned down, another video can be handed in.")
    QuestResponse submit(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable String questId,
            @PathVariable UUID submissionId,
            @Valid @RequestBody SubmitRequest request) {
        return QuestResponse.of(quests.submit(caller.userId(), questId, submissionId, request.videoId()));
    }
}
