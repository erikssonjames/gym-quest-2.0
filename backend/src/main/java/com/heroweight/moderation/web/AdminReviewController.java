package com.heroweight.moderation.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.moderation.review.Reviews;
import com.heroweight.moderation.web.ModerationDtos.DecidedReviewPageResponse;
import com.heroweight.moderation.web.ModerationDtos.DecisionRequest;
import com.heroweight.moderation.web.ModerationDtos.ReviewResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The review queue, for the people who decide. Everything under /api/v1/admin requires the admin role. */
@RestController
@RequestMapping("/api/v1/admin/reviews")
@Tag(name = "admin")
@SecurityRequirement(name = "accessToken")
class AdminReviewController {

    private final Reviews reviews;

    AdminReviewController(Reviews reviews) {
        this.reviews = reviews;
    }

    @GetMapping
    @Operation(
            operationId = "listReviews",
            summary = "Everything that waits for a reviewer",
            description = "Held XP and appeals in one list, the one that has waited longest first, 100 at most. "
                    + "A thing joins the list a moment after it happened.")
    List<ReviewResponse> list() {
        return reviews.waiting().stream().map(ReviewResponse::of).toList();
    }

    @GetMapping("/decided")
    @Operation(
            operationId = "listDecidedReviews",
            summary = "What reviewers decided, the latest first",
            description = "30 at a time, each with who decided it and what they wrote down. A review whose "
                    + "subject went away before anybody decided is not listed, and neither is one about an "
                    + "account that was erased since. `review_not_found` for a `before` that is not a "
                    + "decided review.")
    DecidedReviewPageResponse decided(
            @Parameter(description = "The `next` of the stretch before. Left out, the latest decisions.")
                    @RequestParam(required = false)
                    UUID before) {
        return DecidedReviewPageResponse.of(reviews.decided(before));
    }

    @PutMapping("/{reviewId}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "decideReview",
            summary = "Let it through, or turn it down",
            description = "The decision is final and is stored with the reviewer. What follows from it (XP paid, "
                    + "a sanction lifted) happens a moment later. Sending the same decision again changes "
                    + "nothing; a review that was decided otherwise, or whose subject went away, answers "
                    + "`review_closed`.")
    void decide(
            @AuthenticationPrincipal CurrentUser reviewer,
            @PathVariable UUID reviewId,
            @Valid @RequestBody DecisionRequest request) {
        reviews.decide(reviewer.userId(), reviewId, request.approved(), request.note());
    }
}
