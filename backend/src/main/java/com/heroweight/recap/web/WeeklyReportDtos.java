package com.heroweight.recap.web;

import com.heroweight.progression.XpWeeks;
import com.heroweight.quests.RewardWeeks;
import com.heroweight.recap.weekly.Contents;
import com.heroweight.recap.weekly.WeeklyReports;
import com.heroweight.records.Measure;
import com.heroweight.records.TrainingWeeks;
import com.heroweight.records.TrainingWeeks.Count;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Muscle;
import com.heroweight.training.Skill;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** The response bodies of the weekly reports. What is missing from one is not known, and is never zero. */
final class WeeklyReportDtos {

    /** How many badges that come next are named. */
    private static final int BADGES_NAMED = 2;

    private WeeklyReportDtos() {}

    @Schema(name = "WeeklyReportPage", description = "One stretch of the player's weekly reports, the latest first.")
    record ArchiveResponse(
            @NotNull List<SummaryResponse> reports,
            @Schema(description = "What to pass as `before` for the stretch after this one. Missing at the end.")
                    LocalDate next,
            @Schema(description = "The report that comes next. Missing when no session was done for one yet.")
                    ComingResponse coming) {

        static ArchiveResponse of(WeeklyReports.Archive archive) {
            return new ArchiveResponse(
                    archive.reports().stream().map(SummaryResponse::of).toList(),
                    archive.next(),
                    archive.coming() == null
                            ? null
                            : new ComingResponse(
                                    archive.coming().week(),
                                    archive.coming().week().plusDays(6),
                                    archive.coming().readyAt()));
        }
    }

    @Schema(name = "WeeklyReportComing", description = "A week that has a session in it and no report yet.")
    record ComingResponse(
            @Schema(description = "The Monday.") @NotNull LocalDate from,
            @Schema(description = "The Sunday.") @NotNull LocalDate to,
            @NotNull Instant readyAt) {}

    @Schema(name = "WeeklyReportSummary", description = "A weekly report as a line of a list.")
    record SummaryResponse(
            @NotNull UUID id,
            @Schema(description = "The Monday.") @NotNull LocalDate from,
            @Schema(description = "The Sunday.") @NotNull LocalDate to,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sessions,
            @Schema(requiredMode = RequiredMode.REQUIRED) long xp,
            @Schema(description = "How many records the week set.", requiredMode = RequiredMode.REQUIRED) int records) {

        static SummaryResponse of(WeeklyReports.Written report) {
            Contents contents = report.contents();
            return new SummaryResponse(
                    report.id(),
                    report.week(),
                    report.week().plusDays(6),
                    contents.training().sessions().size(),
                    contents.xp().xp(),
                    contents.training().records().size());
        }
    }

    @Schema(name = "WeeklyReport", description = "What a week came to.")
    record ReportResponse(
            @NotNull UUID id,
            @Schema(description = "The Monday.") @NotNull LocalDate from,
            @Schema(description = "The Sunday.") @NotNull LocalDate to,
            @Schema(
                            description = "Whether it is the first week the player trained in, with nothing before it to "
                                    + "be compared with.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean first,
            @Schema(description = "The counts of the week, in the order to show them in.") @NotNull
                    List<CountResponse> counts,
            @Schema(description = "What the numbers are made of, the earliest first.") @NotNull
                    List<SessionResponse> sessions,
            @NotNull XpResponse xp,
            @Schema(description = "The records the week set. One that was beaten twice is told once.") @NotNull
                    List<RecordResponse> records,
            @Schema(description = "The quests claimed in the week, the earliest first.") @NotNull
                    List<QuestResponse> quests,
            @Schema(description = "The badge tiers reached in the week, the earliest first.") @NotNull
                    List<BadgeResponse> badges,
            @Schema(description = "A part of HeroWeight Plus: missing without it.") InsightsResponse insights) {

        static ReportResponse of(WeeklyReports.Written report, boolean member) {
            Contents contents = report.contents();
            TrainingWeeks.Week training = contents.training();
            return new ReportResponse(
                    report.id(),
                    report.week(),
                    report.week().plusDays(6),
                    training.firstWeek().equals(report.week()),
                    training.counts().stream()
                            .map(count -> new CountResponse(count.count(), count.value()))
                            .toList(),
                    training.sessions().stream().map(SessionResponse::of).toList(),
                    XpResponse.of(contents.xp()),
                    training.records().stream()
                            .map(record -> new RecordResponse(record.workoutId(), record.exerciseId(), record.text()))
                            .toList(),
                    contents.rewards().quests().stream()
                            .map(quest -> new QuestResponse(quest.title(), quest.xp()))
                            .toList(),
                    contents.rewards().badges().stream()
                            .map(badge -> new BadgeResponse(badge.badgeId(), badge.name(), badge.tier(), badge.xp()))
                            .toList(),
                    member ? InsightsResponse.of(contents) : null);
        }
    }

    @Schema(name = "WeeklyReportCount")
    record CountResponse(
            @Schema(
                            description = "SESSIONS, TRAINING_DAYS, SETS: how many. VOLUME: the weight of every set times "
                                    + "its reps, in kilograms. MINUTES: the length of all sessions together.")
                    @NotNull
                    Count count,
            @NotNull BigDecimal value) {}

    @Schema(name = "WeeklyReportSession")
    record SessionResponse(
            @NotNull UUID workoutId,
            @NotNull Instant at,
            @Schema(description = "The player's own day it belongs to.") @NotNull LocalDate day,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sets,
            @Schema(requiredMode = RequiredMode.REQUIRED) long minutes) {

        static SessionResponse of(TrainingWeeks.Session session) {
            return new SessionResponse(
                    session.workoutId(), session.at(), session.day(), session.sets(), session.minutes());
        }
    }

    @Schema(name = "WeeklyReportXp", description = "What the week paid, and what that did to the player's levels.")
    record XpResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) long total,
            @Schema(requiredMode = RequiredMode.REQUIRED) long workouts,
            @Schema(requiredMode = RequiredMode.REQUIRED) long quests,
            @Schema(requiredMode = RequiredMode.REQUIRED) long badges,
            @Schema(description = "When the week began.", requiredMode = RequiredMode.REQUIRED) int levelBefore,
            @Schema(description = "When it ended.", requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(description = "When it ended.") @NotNull String rankId,
            @NotNull String rankName,
            @Schema(description = "The skills that reached a new level in the week.") @NotNull
                    List<SkillLevelResponse> skillLevels) {

        static XpResponse of(XpWeeks.Week xp) {
            return new XpResponse(
                    xp.xp(),
                    xp.workoutXp(),
                    xp.questXp(),
                    xp.badgeXp(),
                    xp.before().level(),
                    xp.after().level(),
                    xp.after().rankId(),
                    xp.after().rankName(),
                    xp.skills().stream()
                            .filter(skill -> skill.level() > skill.levelBefore())
                            .map(skill -> new SkillLevelResponse(skill.skill(), skill.levelBefore(), skill.level()))
                            .toList());
        }
    }

    @Schema(name = "WeeklyReportSkillLevel")
    record SkillLevelResponse(
            @NotNull Skill skill,
            @Schema(requiredMode = RequiredMode.REQUIRED) int before,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level) {}

    @Schema(name = "WeeklyReportRecord")
    record RecordResponse(
            @Schema(description = "The session it was set in.") @NotNull UUID workoutId,
            @NotNull UUID exerciseId,
            @Schema(description = "A sentence to show as it is.") @NotNull String text) {}

    @Schema(name = "WeeklyReportQuest")
    record QuestResponse(@NotNull String title, @Schema(requiredMode = RequiredMode.REQUIRED) int xp) {}

    @Schema(name = "WeeklyReportBadge")
    record BadgeResponse(
            @NotNull String badgeId,
            @NotNull String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) int tier,
            @Schema(requiredMode = RequiredMode.REQUIRED) int xp) {}

    @Schema(
            name = "WeeklyReportInsights",
            description = "The week next to the ones before it. It says what was done and what changed, and never "
                    + "whether it was enough.")
    record InsightsResponse(
            @Schema(
                            description = "The Monday of the first week that has averages to be compared with. After this "
                                    + "week while there are none.")
                    @NotNull
                    LocalDate averagesFrom,
            @Schema(description = "In the order of `counts`.") @NotNull List<ComparisonResponse> comparisons,
            @Schema(
                            description = "Exercises of the week whose best of the last four weeks is above their best of "
                                    + "the four before, the strongest first.")
                    @NotNull
                    List<ImprovementResponse> improvements,
            @Schema(description = "The muscles the week trained, and the ones the weeks before it did.") @NotNull
                    List<MuscleResponse> muscles,
            @Schema(description = "The last weeks up to this one, the earliest first. None from before the first session.")
                    @NotNull
                    List<WeekDaysResponse> weeks,
            @Schema(description = "Exercises of the week without a new best for a while, the longest first.") @NotNull
                    List<PlateauResponse> plateaus,
            @NotNull MilestonesResponse milestones) {

        static InsightsResponse of(Contents contents) {
            TrainingWeeks.Week training = contents.training();
            return new InsightsResponse(
                    training.averagesFrom(),
                    training.counts().stream()
                            .map(count -> new ComparisonResponse(
                                    count.count(), count.value(), count.lastWeek(), count.average()))
                            .toList(),
                    training.improvements().stream().map(ImprovementResponse::of).toList(),
                    training.muscles().stream()
                            .map(muscle -> new MuscleResponse(
                                    muscle.muscle(),
                                    muscle.directSets(),
                                    muscle.indirectSets(),
                                    muscle.averageDirectSets()))
                            .toList(),
                    training.weeks().stream()
                            .map(week -> new WeekDaysResponse(week.monday(), week.days()))
                            .toList(),
                    training.plateaus().stream().map(PlateauResponse::of).toList(),
                    MilestonesResponse.of(contents));
        }
    }

    @Schema(name = "WeeklyReportComparison", description = "One count of the week next to the weeks before it.")
    record ComparisonResponse(
            @NotNull Count count,
            @NotNull BigDecimal value,
            @Schema(description = "0 when nothing was done then. Missing in the player's first week.") BigDecimal lastWeek,
            @Schema(description = "The average of the four weeks before. Missing until there are four.")
                    BigDecimal average) {}

    @Schema(name = "WeeklyReportReached", description = "What an exercise reached in one session.")
    record ReachedResponse(@NotNull UUID workoutId, @NotNull LocalDate day, @NotNull BigDecimal value) {

        static ReachedResponse of(TrainingWeeks.Reached reached) {
            return new ReachedResponse(reached.workoutId(), reached.day(), reached.value());
        }
    }

    @Schema(name = "WeeklyReportImprovement")
    record ImprovementResponse(
            @NotNull UUID exerciseId,
            @NotNull String exerciseName,
            @NotNull ExerciseKind kind,
            @Schema(description = "What is compared: ONE_REP_MAX (an estimate) in kilograms, REPS, or SECONDS.") @NotNull
                    Measure measure,
            @Schema(description = "The best of the four weeks before the last four.") @NotNull ReachedResponse before,
            @Schema(description = "The best of the last four weeks.") @NotNull ReachedResponse now,
            @Schema(description = "How far apart they are, in percent of the one before.") @NotNull BigDecimal percent,
            @Schema(
                            description = "How many sessions with the exercise there were in the eight weeks.",
                            requiredMode = RequiredMode.REQUIRED)
                    int sessions) {

        static ImprovementResponse of(TrainingWeeks.Improved improved) {
            return new ImprovementResponse(
                    improved.exerciseId(),
                    improved.exerciseName(),
                    improved.kind(),
                    improved.measure(),
                    ReachedResponse.of(improved.before()),
                    ReachedResponse.of(improved.now()),
                    improved.percent(),
                    improved.sessions());
        }
    }

    @Schema(name = "WeeklyReportMuscle")
    record MuscleResponse(
            @NotNull Muscle muscle,
            @Schema(description = "Sets of exercises that are done for it.", requiredMode = RequiredMode.REQUIRED)
                    int directSets,
            @Schema(description = "Sets of exercises it works along in.", requiredMode = RequiredMode.REQUIRED)
                    int indirectSets,
            @Schema(description = "Direct sets a week over the four weeks before. Missing until there are four.")
                    BigDecimal averageDirectSets) {}

    @Schema(name = "WeeklyReportWeek")
    record WeekDaysResponse(
            @Schema(description = "The Monday.") @NotNull LocalDate from,
            @Schema(description = "On how many days the player trained.", requiredMode = RequiredMode.REQUIRED)
                    int days) {}

    @Schema(name = "WeeklyReportPlateau")
    record PlateauResponse(
            @NotNull UUID exerciseId,
            @NotNull String exerciseName,
            @NotNull ExerciseKind kind,
            @NotNull Measure measure,
            @Schema(description = "The best, which still stood when the week ended.") @NotNull ReachedResponse best,
            @Schema(description = "How many sessions came after it.", requiredMode = RequiredMode.REQUIRED)
                    int sessions) {

        static PlateauResponse of(TrainingWeeks.Plateau plateau) {
            return new PlateauResponse(
                    plateau.exerciseId(),
                    plateau.exerciseName(),
                    plateau.kind(),
                    plateau.measure(),
                    ReachedResponse.of(plateau.best()),
                    plateau.sessions());
        }
    }

    @Schema(name = "WeeklyReportMilestones", description = "What was closest when the week ended.")
    record MilestonesResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) int nextLevel,
            @Schema(requiredMode = RequiredMode.REQUIRED) long xpToNextLevel,
            @Schema(description = "The skill that was closest to its next level. Missing when none has earned anything.")
                    NextSkillLevelResponse skill,
            @Schema(description = "The badge tiers the player was the furthest along to.") @NotNull
                    List<NextTierResponse> badges) {

        static MilestonesResponse of(Contents contents) {
            XpWeeks.Week xp = contents.xp();
            return new MilestonesResponse(
                    xp.after().level() + 1,
                    xp.after().xpToNext(),
                    xp.skills().stream()
                            .min(Comparator.comparingLong(XpWeeks.SkillStanding::xpToNext))
                            .map(skill ->
                                    new NextSkillLevelResponse(skill.skill(), skill.level() + 1, skill.xpToNext()))
                            .orElse(null),
                    contents.rewards().next().stream()
                            .limit(BADGES_NAMED)
                            .map(NextTierResponse::of)
                            .toList());
        }
    }

    @Schema(name = "WeeklyReportNextSkillLevel")
    record NextSkillLevelResponse(
            @NotNull Skill skill,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(requiredMode = RequiredMode.REQUIRED) long xpToGo) {}

    @Schema(name = "WeeklyReportNextTier")
    record NextTierResponse(
            @NotNull String badgeId,
            @NotNull String name,
            @Schema(
                            description = "What it counts, for the app to pick a unit by.",
                            allowableValues = {
                                "WORKOUTS",
                                "SETS",
                                "REPS",
                                "HOLD_SECONDS",
                                "TRAINING_DAYS",
                                "SKILLS_TRAINED",
                                "STREAK_WEEKS"
                            })
                    @NotNull
                    String metric,
            @Schema(requiredMode = RequiredMode.REQUIRED) int tier,
            @Schema(requiredMode = RequiredMode.REQUIRED) long progress,
            @Schema(requiredMode = RequiredMode.REQUIRED) int target) {

        static NextTierResponse of(RewardWeeks.NextTier tier) {
            return new NextTierResponse(
                    tier.badgeId(), tier.name(), tier.metric(), tier.tier(), tier.progress(), tier.target());
        }
    }
}
