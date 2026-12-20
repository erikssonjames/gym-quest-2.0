import { useLocalSearchParams } from 'expo-router';
import { Fragment, useState } from 'react';
import { View } from 'react-native';

import { formatDay, formatNumber, formatXp, formatXpAmount } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { PartOfPlus } from '@/membership/part-of-plus';
import { skillOf } from '@/progression/labels';
import { hasCode } from '@/records/analysis-parts';
import { useWeeklyReport, type ReportInsights, type WeeklyReport } from '@/reports/api';
import { ShareReport } from '@/reports/share';
import {
  baselineNote,
  comparisonView,
  countName,
  daysOf,
  describeWeeks,
  FIRST_WEEK,
  formatCountValue,
  improvementView,
  levelLine,
  milestoneViews,
  muscleView,
  plateauView,
  sessionLine,
  weekLabel,
  weekName,
  xpSources,
} from '@/reports/words';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow, Stat } from '@/ui/list-row';
import { ProgressBar } from '@/ui/progress-bar';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * What one week came to: its sessions, time, XP, levels, records and rewards, for everybody. For
 * members also the week next to the ones before it. Every line opens the sessions it comes from.
 */
export default function ReportScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const report = useWeeklyReport(id);
  const membership = useMembership();
  const [sharing, setSharing] = useState(false);

  if (!report.data) {
    if (hasCode(report.error, 'report_not_found')) {
      return (
        <Screen>
          <ScreenHeader title="Weekly report" backTo="/reports" />
          <Card size="flush">
            <EmptyState
              icon="weeklyReport"
              title="This report is gone"
              line="The sessions of its week were deleted, so there is nothing left to report."
            />
          </Card>
        </Screen>
      );
    }
    return report.isError ? (
      <ErrorState error={report.error} onRetry={() => report.refetch()} />
    ) : (
      <Loading label="Loading the report" />
    );
  }
  const week = report.data;
  const shownPlus = membership.data?.shown ?? false;

  return (
    <Screen>
      <ScreenHeader title={weekName(week)} subtitle="Weekly report" backTo="/reports" />

      {week.first && !week.insights && <Note text={FIRST_WEEK} />}
      {week.insights && <BaselineNote report={week} insights={week.insights} />}

      <Counts report={week} />
      <Sessions report={week} />
      <Xp report={week} />
      <Records report={week} />
      <Rewards report={week} />

      {week.insights ? (
        <Insights report={week} insights={week.insights} />
      ) : (
        shownPlus && (
          <Section label="Next to the weeks before">
            <PartOfPlus
              icon="analysis"
              what="Comparing your weeks"
              line="Each week next to the one before and your average, your strongest improvements, the muscles you trained and what is closest."
            />
          </Section>
        )
      )}

      <Button variant="secondary" onPress={() => setSharing(true)}>
        <ButtonText>Share</ButtonText>
      </Button>
      {sharing && <ShareReport report={week} close={() => setSharing(false)} />}
    </Screen>
  );
}

function Note({ text }: { text: string }) {
  return (
    <Card size="flush">
      <ListRow leading={<IconTile name="note" />} title={text} titleLines={5} />
    </Card>
  );
}

function BaselineNote({ report, insights }: { report: WeeklyReport; insights: ReportInsights }) {
  const note = baselineNote(report, insights);
  return note ? <Note text={note} /> : null;
}

/** The counts of the week, three to a row. */
function Counts({ report }: { report: WeeklyReport }) {
  const rows = [];
  for (let index = 0; index < report.counts.length; index += 3) {
    rows.push(report.counts.slice(index, index + 3));
  }
  return (
    <Section label="The week">
      <Card>
        <View className="gap-4">
          {rows.map((row) => (
            <View key={row[0].count} className="flex-row gap-3">
              {row.map((one) => (
                <Stat key={one.count} value={formatCountValue(one.count, one.value)} label={countName(one.count)} />
              ))}
              {/* A short last row keeps the columns of the ones above it. */}
              {Array.from({ length: 3 - row.length }, (_, index) => (
                <View key={index} className="flex-1" />
              ))}
            </View>
          ))}
        </View>
      </Card>
    </Section>
  );
}

function Sessions({ report }: { report: WeeklyReport }) {
  return (
    <Section label="Sessions">
      <Card size="flush">
        {report.sessions.map((session, index) => (
          <Fragment key={session.workoutId}>
            {index > 0 && <Divider />}
            <ListRow
              href={{ pathname: '/sessions/[id]', params: { id: session.workoutId } }}
              leading={<IconTile name="session" />}
              title={formatDay(session.at)}
              subtitle={sessionLine(session)}
            />
          </Fragment>
        ))}
      </Card>
    </Section>
  );
}

function Xp({ report }: { report: WeeklyReport }) {
  const { xp } = report;
  return (
    <Section label="XP and levels" icon="xp" tone="xp">
      <Card size="flush">
        <ListRow
          leading={<IconTile name="xp" tone="xp" />}
          title={formatXp(xp.total)}
          subtitle={xpSources(report)}
        />
        <Divider />
        <ListRow leading={<IconTile name="rank" tone="xp" />} title={levelLine(report)} />
        {xp.skillLevels.map((skill) => (
          <Fragment key={skill.skill}>
            <Divider />
            <ListRow
              leading={<IconTile name={skillOf(skill.skill).icon} tone="xp" />}
              title={`${skillOf(skill.skill).label} level ${formatNumber(skill.before)} to ${formatNumber(skill.level)}`}
            />
          </Fragment>
        ))}
      </Card>
    </Section>
  );
}

function Records({ report }: { report: WeeklyReport }) {
  if (report.records.length === 0) {
    return null;
  }
  return (
    <Section label="Personal records" icon="personalRecord" tone="record">
      <Card size="flush">
        {report.records.map((record, index) => (
          <Fragment key={`${record.workoutId}:${index}`}>
            {index > 0 && <Divider />}
            <ListRow
              href={{ pathname: '/sessions/[id]', params: { id: record.workoutId } }}
              leading={<IconTile name="personalRecord" tone="record" />}
              title={record.text}
              titleLines={3}
            />
          </Fragment>
        ))}
      </Card>
    </Section>
  );
}

function Rewards({ report }: { report: WeeklyReport }) {
  if (report.quests.length === 0 && report.badges.length === 0) {
    return null;
  }
  return (
    <Section label="Quests and badges" icon="quests" tone="xp">
      <Card size="flush">
        {report.quests.map((quest, index) => (
          <Fragment key={`quest:${index}`}>
            {index > 0 && <Divider />}
            <ListRow
              leading={<IconTile name="quests" tone="xp" />}
              title={quest.title}
              trailing={<Text variant="strong">{formatXpAmount(quest.xp)}</Text>}
            />
          </Fragment>
        ))}
        {report.badges.map((badge, index) => (
          <Fragment key={`badge:${badge.badgeId}:${badge.tier}`}>
            {(index > 0 || report.quests.length > 0) && <Divider />}
            <ListRow
              href="/progress"
              leading={<IconTile name="rank" tone="xp" />}
              title={`${badge.name}, tier ${formatNumber(badge.tier)}`}
              subtitle={formatXpAmount(badge.xp)}
            />
          </Fragment>
        ))}
      </Card>
    </Section>
  );
}

/** What only members see: the week next to the ones before it, and what is closest. */
function Insights({ report, insights }: { report: WeeklyReport; insights: ReportInsights }) {
  const week = daysOf(report);
  return (
    <>
      <Section label="Next to the weeks before" icon="analysis" tone="record">
        <Card size="flush">
          {insights.comparisons.map((comparison, index) => {
            const view = comparisonView(comparison);
            return (
              <Fragment key={comparison.count}>
                {index > 0 && <Divider />}
                <ListRow title={view.title} trailing={<Text variant="strong">{view.amount}</Text>}>
                  {view.lines.map((line) => (
                    <Text key={line} variant="muted">
                      {line}
                    </Text>
                  ))}
                </ListRow>
              </Fragment>
            );
          })}
        </Card>
      </Section>

      {insights.improvements.length > 0 && (
        <Section label="Strongest improvements" note="Best of 4 weeks">
          <Card size="flush">
            {insights.improvements.map((improvement, index) => {
              const view = improvementView(improvement);
              return (
                <Fragment key={improvement.exerciseId}>
                  {index > 0 && <Divider />}
                  <ListRow
                    href={{ pathname: '/sessions/[id]', params: { id: improvement.now.workoutId } }}
                    leading={<IconTile name="chart" tone="record" />}
                    title={view.title}
                    subtitle={view.subtitle}>
                    <Text variant="muted">{view.line}</Text>
                  </ListRow>
                </Fragment>
              );
            })}
          </Card>
        </Section>
      )}

      {insights.muscles.length > 0 && (
        <Section label="Muscles" note="Sets of the week">
          <Card size="flush">
            {insights.muscles.map((muscle, index) => {
              const view = muscleView(muscle);
              return (
                <Fragment key={muscle.muscle}>
                  {index > 0 && <Divider />}
                  <ListRow
                    href={{
                      pathname: '/analysis/muscles/[muscle]',
                      params: { muscle: muscle.muscle, choice: 'CUSTOM', ...week },
                    }}
                    title={view.title}
                    subtitle={view.subtitle}
                  />
                </Fragment>
              );
            })}
          </Card>
        </Section>
      )}

      {insights.weeks.length > 0 && <DaysTrained weeks={insights.weeks} />}

      {insights.plateaus.length > 0 && (
        <Section label="Without a new best">
          <Card size="flush">
            {insights.plateaus.map((plateau, index) => {
              const view = plateauView(plateau);
              return (
                <Fragment key={plateau.exerciseId}>
                  {index > 0 && <Divider />}
                  <ListRow
                    href={{ pathname: '/sessions/[id]', params: { id: plateau.best.workoutId } }}
                    leading={<IconTile name="personalRecord" />}
                    title={view.title}
                    titleLines={2}
                    subtitle={view.subtitle}
                  />
                </Fragment>
              );
            })}
          </Card>
        </Section>
      )}

      <Section label="Closest" note="When the week ended">
        <Card size="flush">
          {milestoneViews(insights.milestones).map((row, index) => (
            <Fragment key={row.key}>
              {index > 0 && <Divider />}
              <ListRow
                leading={<IconTile name={row.key.startsWith('badge') ? 'rank' : 'xp'} tone="xp" />}
                title={row.title}
                subtitle={row.subtitle}>
                {row.progress !== undefined && <ProgressBar size="sm" tone="xp" value={row.progress} />}
              </ListRow>
            </Fragment>
          ))}
        </Card>
      </Section>
    </>
  );
}

/** Days trained in each of the last weeks, as bars from Monday to Sunday. */
function DaysTrained({ weeks }: { weeks: { from: string; days: number }[] }) {
  const tall = 112;
  return (
    <Section label="Days trained" note={`Last ${weeks.length} weeks`}>
      <Card>
        <View
          accessible
          accessibilityLabel={describeWeeks(weeks)}
          className="flex-row items-end gap-2">
          {weeks.map((week) => (
            <View key={week.from} className="flex-1 items-center gap-1">
              <Text variant="muted">{formatNumber(week.days)}</Text>
              <View
                className={`w-full rounded-sm ${week.days > 0 ? 'bg-primary' : 'bg-secondary'}`}
                style={{ height: Math.max(4, (tall * week.days) / 7) }}
              />
              <Text variant="muted" numberOfLines={1}>
                {weekLabel(week.from)}
              </Text>
            </View>
          ))}
        </View>
      </Card>
    </Section>
  );
}
