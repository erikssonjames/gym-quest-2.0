package com.heroweight.quests.play;

import com.heroweight.platform.Ids;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardKind;
import com.heroweight.quests.RewardWithdrawn;
import com.heroweight.quests.catalog.Badge;
import com.heroweight.quests.catalog.QuestCatalog;
import com.heroweight.quests.rules.QuestRulesInForce;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The badges of a player. A badge counts one thing for as long as the player plays, and has tiers
 * along the way. A tier is awarded, and pays, the moment a workout takes the count to it; nobody
 * claims it. It is withdrawn again when a workout goes away and the count falls below it.
 */
@Service
public class Badges {

    private static final Logger log = LoggerFactory.getLogger(Badges.class);

    /**
     * One badge as one player stands in it.
     *
     * @param tier the highest tier the player holds; 0 before the first
     * @param progress what the badge counts, as it stands now
     */
    public record Standing(Badge badge, int tier, long progress) {

        /** The tier the player is working towards, or empty when they hold the last one. */
        public Optional<Badge.Tier> next() {
            return badge.getTiers().stream().filter(candidate -> candidate.tier() > tier).findFirst();
        }
    }

    private final QuestCatalog catalog;
    private final Activities activities;
    private final BadgeAwardRepository awards;
    private final QuestRulesInForce rules;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Badges(
            QuestCatalog catalog,
            Activities activities,
            BadgeAwardRepository awards,
            QuestRulesInForce rules,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.catalog = catalog;
        this.activities = activities;
        this.awards = awards;
        this.rules = rules;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** Every badge in play with where the player stands in it, in the order badges are listed. */
    @Transactional(readOnly = true)
    public List<Standing> standings(UUID userId) {
        List<Done> done = activities.counting(userId);
        Map<String, Integer> held = new HashMap<>();
        awards.findByUserIdAndWithdrawnAtIsNull(userId)
                .forEach(award -> held.merge(award.getBadgeId(), award.getTier(), Math::max));
        return catalog.badges().stream()
                .map(badge -> new Standing(badge, held.getOrDefault(badge.getId(), 0), counted(badge, done)))
                .toList();
    }

    /**
     * Awards the tiers a player has reached and does not hold yet, after a workout started
     * counting. Each pays its XP once.
     *
     * @param done the workouts that count now
     */
    @Transactional
    public void award(UUID userId, List<Done> done) {
        Map<String, List<Integer>> held = new HashMap<>();
        awards.findByUserIdAndWithdrawnAtIsNull(userId)
                .forEach(award -> held.computeIfAbsent(award.getBadgeId(), badge -> new ArrayList<>())
                        .add(award.getTier()));
        Instant now = clock.instant();
        for (Badge badge : catalog.badges()) {
            long count = counted(badge, done);
            for (Badge.Tier tier : badge.getTiers()) {
                if (tier.target() > count || held.getOrDefault(badge.getId(), List.of()).contains(tier.tier())) {
                    continue;
                }
                BadgeAward award =
                        awards.save(new BadgeAward(Ids.newId(), userId, badge.getId(), tier.tier(), tier.xp(), now));
                publisher.publishEvent(new RewardEarned(
                        award.getId(),
                        RewardKind.BADGE,
                        userId,
                        "%s, tier %d".formatted(badge.getName(), tier.tier()),
                        tier.xp(),
                        badge.getRewardSkill(),
                        now,
                        true));
                log.atInfo()
                        .addKeyValue("badgeId", badge.getId())
                        .addKeyValue("tier", tier.tier())
                        .addKeyValue("xp", tier.xp())
                        .log("badge tier reached");
            }
        }
    }

    /**
     * Takes back the tiers a player no longer reaches, after a workout stopped counting.
     *
     * @param done the workouts that count now
     */
    @Transactional
    public void withdrawUnmet(UUID userId, List<Done> done) {
        Instant now = clock.instant();
        Map<String, Long> counts = new HashMap<>();
        for (BadgeAward award : awards.findByUserIdAndWithdrawnAtIsNull(userId)) {
            Optional<Badge> badge = catalog.badge(award.getBadgeId());
            Optional<Badge.Tier> tier = badge.flatMap(found -> found.getTiers().stream()
                    .filter(candidate -> candidate.tier() == award.getTier())
                    .findFirst());
            if (tier.isEmpty()) {
                continue;
            }
            long count = counts.computeIfAbsent(award.getBadgeId(), id -> counted(badge.get(), done));
            if (count >= tier.get().target()) {
                continue;
            }
            award.withdraw(now);
            publisher.publishEvent(new RewardWithdrawn(award.getId(), RewardKind.BADGE, userId));
            log.atInfo()
                    .addKeyValue("badgeId", award.getBadgeId())
                    .addKeyValue("tier", award.getTier())
                    .log("badge tier withdrawn");
        }
    }

    @Transactional
    public void eraseAllOf(UUID userId) {
        awards.deleteByUserId(userId);
    }

    private long counted(Badge badge, List<Done> done) {
        return Tally.of(
                badge.getMetric(),
                new Tally.Filter(badge.getSkill(), badge.getExerciseId()),
                done,
                rules.get().streak().daysPerWeek());
    }
}
