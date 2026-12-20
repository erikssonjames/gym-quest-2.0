import { Redirect, router, useLocalSearchParams } from 'expo-router';
import { Fragment, useState } from 'react';
import { View } from 'react-native';

import { ApiError } from '@/api/errors';
import { formatCount } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { useExerciseHistory, type HistorySession } from '@/records/api';
import {
  changeSinceFirst,
  describeSeries,
  endsOf,
  formatTick,
  seriesOf,
  sessionView,
  type Series,
} from '@/records/history';
import { useExerciseLookup } from '@/training/api';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { DateTile } from '@/ui/game/rows';
import { LineChart } from '@/ui/line-chart';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/** How many sessions are listed before the rest is asked for. */
const LISTED = 10;

/**
 * How one exercise has developed: a chart for each measure, and every session behind them. It is a
 * part of HeroWeight Plus: somebody without it is told so here, and the backend would refuse them.
 * The sessions are the ones that count, like for the records it is reached from.
 */
export default function ExerciseHistoryScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const membership = useMembership();
  const exercise = useExerciseLookup();
  const active = membership.data?.active ?? false;
  const history = useExerciseHistory(id, active);
  const name = history.data?.exerciseName ?? exercise(id)?.name ?? 'Exercise history';

  if (!membership.data) {
    return membership.isError ? (
      <ErrorState error={membership.error} onRetry={() => membership.refetch()} />
    ) : (
      <Loading label="Loading the history" />
    );
  }
  if (!membership.data.shown) {
    return <Redirect href="/records" />;
  }
  // What the phone still has of it goes with the membership.
  if (!active || hasCode(history.error, 'membership_required')) {
    return (
      <Screen>
        <ScreenHeader title={name} backTo="/records" />
        <Card size="flush">
          <EmptyState
            icon="chart"
            title="Exercise history is part of HeroWeight Plus"
            line="It shows how each exercise has developed, session by session."
          />
        </Card>
        <Button variant="secondary" onPress={() => router.push('/plus')}>
          <ButtonText>See HeroWeight Plus</ButtonText>
        </Button>
      </Screen>
    );
  }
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

  const { sessions } = history.data;
  return (
    <Screen>
      <ScreenHeader
        title={name}
        subtitle={
          sessions.length === 1
            ? 'The charts start with your second session.'
            : `How your ${formatCount(sessions.length, 'session')} with it went.`
        }
        backTo="/records"
      />
      {seriesOf(history.data).map((series) => (
        <SeriesChart key={series.of} series={series} />
      ))}
      <SessionsOf sessions={sessions} />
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
      </Card>
    </Section>
  );
}

/** Every session behind the charts, the latest first: the same numbers, to read. */
function SessionsOf({ sessions }: { sessions: HistorySession[] }) {
  const [all, setAll] = useState(false);
  const latest = [...sessions].reverse();
  const listed = all ? latest : latest.slice(0, LISTED);
  return (
    <Section label="Sessions">
      <Card size="flush">
        {listed.map((session, index) => (
          <Fragment key={session.workoutId}>
            {index > 0 && <Divider />}
            <ListRow
              href={{ pathname: '/sessions/[id]', params: { id: session.workoutId } }}
              leading={<DateTile date={session.at} />}
              {...sessionView(session)}
            />
          </Fragment>
        ))}
      </Card>
      {listed.length < latest.length && (
        <Button variant="secondary" onPress={() => setAll(true)}>
          <ButtonText>Show all {formatCount(latest.length, 'session')}</ButtonText>
        </Button>
      )}
    </Section>
  );
}

function hasCode(error: unknown, code: string): boolean {
  return error instanceof ApiError && error.code === code;
}
