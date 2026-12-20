import { Link, useLocalSearchParams } from 'expo-router';
import { Fragment, useState } from 'react';
import { View } from 'react-native';

import { dateOf } from '@/lib/days';
import { formatCount, formatFullDate } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { FREE_CHART_DAYS } from '@/membership/plus';
import { hasCode, HowItIsCounted } from '@/records/analysis-parts';
import { useExerciseHistory, type EarlierSession, type HistorySession } from '@/records/api';
import {
  changeSinceFirst,
  describeSeries,
  endsOf,
  formatHistoryDay,
  formatTick,
  inRange,
  RANGES,
  seriesOf,
  sessionView,
  type Range,
  type Series,
} from '@/records/history';
import { useExerciseLookup } from '@/training/api';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { DateTile } from '@/ui/game/rows';
import { LineChart } from '@/ui/line-chart';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { Segmented } from '@/ui/segmented';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/** How many sessions are listed before the rest is asked for. */
const LISTED = 10;

/**
 * How one exercise has developed: a chart for each measure, and every session there is. Everybody has
 * the charts of the last months, with the sessions from before them listed as well. With HeroWeight
 * Plus they go back to the first session (`docs/decisions/0052`). The backend makes the cut, and the
 * sessions are the ones that count, like for the records this is reached from.
 */
export default function ExerciseHistoryScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const membership = useMembership();
  const exercise = useExerciseLookup();
  // Without an answer about Plus it is the free history, which everybody has.
  const plus = membership.data?.active ?? (membership.isError ? false : undefined);
  const history = useExerciseHistory(id, plus);
  const [range, setRange] = useState<Range>('ALL');
  const name = history.data?.exerciseName ?? exercise(id)?.name ?? 'Exercise';

  // The last session with it is gone, also when the phone remembers one.
  if (hasCode(history.error, 'exercise_not_done')) {
    return (
      <Screen>
        <ScreenHeader title={name} backTo="/records" />
        <Card size="flush">
          <EmptyState
            icon="chart"
            title="Nothing to show yet"
            line="Finish a session with this exercise and it is shown here."
          />
        </Card>
      </Screen>
    );
  }
  if (!history.data) {
    return history.isError ? (
      <ErrorState error={history.error} onRetry={() => history.refetch()} />
    ) : (
      <Loading label="Loading the history" />
    );
  }

  const { sessions, earlier, chartsFrom, kind } = history.data;
  const shown = membership.data?.shown ?? false;
  const count = sessions.length + earlier.length;
  // What the backend has cut is not cut again here.
  const charted = chartsFrom ? sessions : inRange(sessions, range);
  const charts = seriesOf({ ...history.data, sessions: charted });
  return (
    <Screen>
      <ScreenHeader
        title={name}
        subtitle={`How your ${count === 1 ? 'session' : formatCount(count, 'session')} with it went.`}
        backTo="/records"
      />
      {!chartsFrom && sessions.length > 1 && (
        <Segmented label="How far back" options={RANGES} value={range} onChange={setRange} />
      )}
      {charts.map((series) => (
        // Another range is another line, so the point that was picked on the old one is let go.
        <SeriesChart key={`${series.of}-${range}`} series={series} />
      ))}
      {charts.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="chart"
            title="No chart of these days"
            line={
              count === 1
                ? 'The charts start with your second session.'
                : 'A chart takes two sessions, and there are fewer.'
            }
          />
        </Card>
      )}
      {(chartsFrom || shown) && (
        <Card size="flush">
          {chartsFrom && (
            <ListRow
              leading={<IconTile name="note" />}
              title={`The charts start on ${formatFullDate(dateOf(chartsFrom))}`}
              titleLines={2}
              subtitle={
                shown
                  ? `They show the last ${FREE_CHART_DAYS} days. With HeroWeight Plus they go back to your first session.`
                  : `They show the last ${FREE_CHART_DAYS} days.`
              }
              href={shown ? '/plus' : undefined}
            />
          )}
          {chartsFrom && shown && <Divider />}
          {shown && (
            <ListRow
              leading={<IconTile name="analysis" />}
              title="Compare two periods"
              subtitle={plus ? 'And see where it is going' : 'Part of HeroWeight Plus'}
              href={{ pathname: '/analysis/[id]', params: { id } }}
            />
          )}
        </Card>
      )}
      <SessionsOf sessions={sessions} earlier={earlier} />
      <HowItIsCounted
        explain={
          kind === 'WEIGHTS' ? ['counts', 'volume', 'average', 'estimate'] : ['counts', 'volume']
        }
      />
    </Screen>
  );
}

/** One measure over time, with the picked session written out above the line. */
function SeriesChart({ series }: { series: Series }) {
  const last = series.points.length - 1;
  // Until a point is picked it is the latest, also when a later one comes in.
  const [picked, setPicked] = useState<number>();
  const selected = picked === undefined || picked > last ? last : picked;
  const point = series.points[selected];
  const change = changeSinceFirst(series, selected);
  const ends = endsOf(series);
  return (
    <Section label={series.name}>
      <Card>
        <View className="flex-row items-end justify-between gap-3">
          <View className="min-w-0 flex-1 gap-0.5">
            <Text variant="stat">{point.amount}</Text>
            <Text variant="muted">{point.detail}</Text>
          </View>
          {change && (
            <View className="items-end gap-0.5">
              <Text variant="strong" className="tabular-nums">
                {change}
              </Text>
              <Text variant="muted">since {ends.from}</Text>
            </View>
          )}
        </View>
        <LineChart
          points={series.points}
          unit={series.unit}
          formatTick={(value) => formatTick(series.unit, value)}
          from={ends.from}
          to={ends.to}
          selected={selected}
          onSelect={setPicked}
          label={describeSeries(series)}
        />
        <Link href={{ pathname: '/sessions/[id]', params: { id: point.workoutId } }} asChild>
          <Button variant="link" size="inline" className="self-start">
            <ButtonText>Open this session</ButtonText>
          </Button>
        </Link>
      </Card>
    </Section>
  );
}

/**
 * Every session there is, the latest first. The ones behind the charts have the same numbers, to
 * read. One from before them says its day, and opens like the others.
 */
function SessionsOf({
  sessions,
  earlier,
}: {
  sessions: HistorySession[];
  earlier: EarlierSession[];
}) {
  const [all, setAll] = useState(false);
  const rows = [
    ...earlier.map(({ workoutId, at, sets }) => ({
      workoutId,
      at,
      title: formatHistoryDay(at),
      subtitle: formatCount(sets, 'set'),
    })),
    ...sessions.map((session) => ({
      workoutId: session.workoutId,
      at: session.at,
      ...sessionView(session),
    })),
  ].reverse();
  const listed = all ? rows : rows.slice(0, LISTED);
  return (
    <Section label="Sessions">
      <Card size="flush">
        {listed.map(({ workoutId, at, title, subtitle }, index) => (
          <Fragment key={workoutId}>
            {index > 0 && <Divider />}
            <ListRow
              href={{ pathname: '/sessions/[id]', params: { id: workoutId } }}
              leading={<DateTile date={at} />}
              title={title}
              subtitle={subtitle}
            />
          </Fragment>
        ))}
      </Card>
      {listed.length < rows.length && (
        <Button variant="secondary" onPress={() => setAll(true)}>
          <ButtonText>Show all {formatCount(rows.length, 'session')}</ButtonText>
        </Button>
      )}
    </Section>
  );
}
