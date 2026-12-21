package com.heroweight.quests;

import com.heroweight.identity.UserDirectory;
import com.heroweight.quests.play.Activities;
import com.heroweight.quests.play.Badges;
import com.heroweight.quests.play.Done;
import com.heroweight.quests.play.Streaks;
import com.heroweight.quests.rules.QuestRulesInForce;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a module that shows a player's profile may ask quests: the streak, and where the player
 * stands in every badge. Both are everybody's to see, like the level ({@code docs/decisions/0054}).
 * What a tier paid, and what the next one pays, are left out: that is the player's own.
 */
@Service
public class PlayerBadges {

    /**
     * One badge as the player stands in it.
     *
     * @param tier the highest tier the player holds; 0 before the first
     * @param progress what the badge counts, as it stands now
     * @param target what the next tier takes; null when the player holds the last one
     */
    public record Shown(
            String id, String name, String detail, Metric metric, int tier, int tiers, long progress, Long target) {}

    /**
     * @param streakWeeks the weeks in a row the player trained, up to this one, by their own calendar
     * @param badges every badge in play, in the order badges are listed
     */
    public record Showcase(int streakWeeks, List<Shown> badges) {}

    private final Badges badges;
    private final Activities activities;
    private final QuestRulesInForce rules;
    private final UserDirectory users;
    private final Clock clock;

    PlayerBadges(Badges badges, Activities activities, QuestRulesInForce rules, UserDirectory users, Clock clock) {
        this.badges = badges;
        this.activities = activities;
        this.rules = rules;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Showcase of(UUID userId) {
        LocalDate today = LocalDate.now(clock.withZone(users.timeZoneOf(userId)));
        int streak = Streaks.current(
                activities.counting(userId).stream().map(Done::day).toList(),
                rules.get().streak().daysPerWeek(),
                today);
        return new Showcase(
                streak,
                badges.standings(userId).stream()
                        .map(standing -> new Shown(
                                standing.badge().getId(),
                                standing.badge().getName(),
                                standing.badge().getDetail(),
                                standing.badge().getMetric(),
                                standing.tier(),
                                standing.badge().getTiers().size(),
                                standing.progress(),
                                standing.next().map(next -> (long) next.target()).orElse(null)))
                        .toList());
    }
}
