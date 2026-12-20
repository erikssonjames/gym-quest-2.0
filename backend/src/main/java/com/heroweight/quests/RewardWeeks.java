package com.heroweight.quests;

import com.heroweight.quests.catalog.Badge;
import com.heroweight.quests.catalog.Quest;
import com.heroweight.quests.catalog.QuestCatalog;
import com.heroweight.quests.play.Activities;
import com.heroweight.quests.play.BadgeAward;
import com.heroweight.quests.play.BadgeAwardRepository;
import com.heroweight.quests.play.Done;
import com.heroweight.quests.play.QuestClaim;
import com.heroweight.quests.play.QuestClaimRepository;
import com.heroweight.quests.play.Tally;
import com.heroweight.quests.rules.QuestRulesInForce;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The quests a player claimed and the badge tiers they reached between two moments, and how far the
 * next tiers were then, for the weekly report. What was withdrawn since is not in it.
 *
 * <p>The report keeps these records as JSON, see {@code records.TrainingWeeks}.
 */
@Service
public class RewardWeeks {

    /** A quest that was claimed. */
    public record Claimed(String questId, String title, int xp) {}

    /** A tier of a badge that was reached. */
    public record TierReached(String badgeId, String name, int tier, int xp) {}

    /**
     * The tier of a badge that comes next.
     *
     * @param metric what is counted: {@code WORKOUTS}, {@code SETS} and so on, as the badge itself says it
     */
    public record NextTier(String badgeId, String name, String metric, int tier, long progress, int target) {}

    /** @param next the tier the player was the furthest along to first; none that had not been begun */
    public record Week(List<Claimed> quests, List<TierReached> badges, List<NextTier> next) {}

    private final QuestClaimRepository claims;
    private final BadgeAwardRepository awards;
    private final Activities activities;
    private final QuestCatalog catalog;
    private final QuestRulesInForce rules;

    RewardWeeks(
            QuestClaimRepository claims,
            BadgeAwardRepository awards,
            Activities activities,
            QuestCatalog catalog,
            QuestRulesInForce rules) {
        this.claims = claims;
        this.awards = awards;
        this.activities = activities;
        this.catalog = catalog;
        this.rules = rules;
    }

    /**
     * @param to the first moment that is not in it any more
     * @param lastDay the player's own day before that moment
     */
    @Transactional(readOnly = true)
    public Week of(UUID userId, Instant from, Instant to, LocalDate lastDay) {
        Predicate<Instant> during = at -> !at.isBefore(from) && at.isBefore(to);
        return new Week(
                claims.findByUserIdAndWithdrawnAtIsNull(userId).stream()
                        .filter(claim -> during.test(claim.getClaimedAt()))
                        .sorted(Comparator.comparing(QuestClaim::getClaimedAt))
                        .map(claim -> new Claimed(
                                claim.getQuestId(),
                                catalog.quest(claim.getQuestId())
                                        .map(Quest::getTitle)
                                        .orElse("Quest"),
                                claim.getXp()))
                        .toList(),
                awards.findByUserIdAndWithdrawnAtIsNull(userId).stream()
                        .filter(award -> during.test(award.getAwardedAt()))
                        .sorted(Comparator.comparing(BadgeAward::getAwardedAt).thenComparing(BadgeAward::getTier))
                        .map(award -> new TierReached(
                                award.getBadgeId(),
                                catalog.badge(award.getBadgeId())
                                        .map(Badge::getName)
                                        .orElse("Badge"),
                                award.getTier(),
                                award.getXp()))
                        .toList(),
                next(activities.counting(userId).stream()
                        .filter(done -> !done.day().isAfter(lastDay))
                        .toList()));
    }

    private List<NextTier> next(List<Done> done) {
        return catalog.badges().stream()
                .flatMap(badge -> {
                    long progress = Tally.of(
                            badge.getMetric(),
                            new Tally.Filter(badge.getSkill(), badge.getExerciseId()),
                            done,
                            rules.get().streak().daysPerWeek());
                    return badge.getTiers().stream()
                            .filter(tier -> progress > 0 && tier.target() > progress)
                            .findFirst()
                            .map(tier -> new NextTier(
                                    badge.getId(),
                                    badge.getName(),
                                    badge.getMetric().name(),
                                    tier.tier(),
                                    progress,
                                    tier.target()))
                            .stream();
                })
                .sorted(Comparator.comparingDouble((NextTier tier) -> (double) tier.progress() / tier.target())
                        .reversed()
                        .thenComparing(NextTier::badgeId))
                .toList();
    }
}
