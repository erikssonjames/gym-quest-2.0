package com.heroweight.progression;

import com.heroweight.progression.ledger.XpEventKind;
import com.heroweight.progression.ledger.XpEventRepository;
import com.heroweight.progression.ledger.XpEventRepository.Earned;
import com.heroweight.progression.ledger.XpSource;
import com.heroweight.progression.rules.LevelCurve;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.rules.RulesInForce;
import com.heroweight.training.Skill;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a player earned between two moments, and what that did to their levels, for the weekly report.
 * Added up from the ledger by when the thing that paid happened: XP that was taken back later is not
 * in it, and XP that was held is in the week it was earned in once it is paid. Levels are worked out
 * with the rules in force.
 *
 * <p>The report keeps these records as JSON, see {@code records.TrainingWeeks}.
 */
@Service
public class XpWeeks {

    /** @param xpToNext how much XP the next level is away */
    public record Standing(int level, String rankId, String rankName, long xpToNext) {}

    /**
     * One skill of a player.
     *
     * @param levelBefore where it stood when the stretch of time began
     * @param xp what it earned in it
     */
    public record SkillStanding(Skill skill, int levelBefore, int level, long xp, long xpToNext) {}

    /**
     * @param workoutXp with what was given back after a sanction was lifted
     * @param skills every skill that has ever earned anything
     */
    public record Week(
            long xp,
            long workoutXp,
            long questXp,
            long badgeXp,
            Standing before,
            Standing after,
            List<SkillStanding> skills) {}

    private final XpEventRepository events;
    private final RulesInForce rules;

    XpWeeks(XpEventRepository events, RulesInForce rules) {
        this.events = events;
        this.rules = rules;
    }

    /** @param to the first moment that is not in it any more */
    @Transactional(readOnly = true)
    public Week of(UUID userId, Instant from, Instant to) {
        List<Earned> earned = events.earnedUntil(userId, from, to, XpEventKind.HOLD);
        RulesInForce.Current current = rules.get();
        long before = earned.stream().mapToLong(Earned::before).sum();
        long during = earned.stream().mapToLong(Earned::during).sum();
        List<SkillStanding> skills = new ArrayList<>();
        for (Skill skill : Skill.values()) {
            List<Earned> its = earned.stream().filter(row -> row.skill() == skill).toList();
            long skillBefore = its.stream().mapToLong(Earned::before).sum();
            long skillDuring = its.stream().mapToLong(Earned::during).sum();
            if (skillBefore + skillDuring > 0) {
                LevelCurve.Standing standing = current.skillCurve().standing(skillBefore + skillDuring);
                skills.add(new SkillStanding(
                        skill,
                        current.skillCurve().levelAt(skillBefore),
                        standing.level(),
                        skillDuring,
                        toNext(standing)));
            }
        }
        return new Week(
                during,
                from(earned, XpSource.WORKOUT) + from(earned, XpSource.RESTORATION),
                from(earned, XpSource.QUEST),
                from(earned, XpSource.BADGE),
                standing(current, before),
                standing(current, before + during),
                List.copyOf(skills));
    }

    private static Standing standing(RulesInForce.Current current, long xp) {
        LevelCurve.Standing standing = current.overallCurve().standing(xp);
        Rules.Rank rank = current.rules().rankAt(standing.level());
        return new Standing(standing.level(), rank.id(), rank.name(), toNext(standing));
    }

    private static long toNext(LevelCurve.Standing standing) {
        return standing.xpForLevel() - standing.xpIntoLevel();
    }

    private static long from(List<Earned> earned, XpSource source) {
        return earned.stream()
                .filter(row -> row.source() == source)
                .mapToLong(Earned::during)
                .sum();
    }
}
