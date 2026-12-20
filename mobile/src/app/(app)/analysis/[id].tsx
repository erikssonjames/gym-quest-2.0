import { Redirect, useLocalSearchParams } from 'expo-router';
import { Fragment, useState } from 'react';
import { View } from 'react-native';

import { dayOf } from '@/lib/days';
import { formatCount } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { PartOfPlus } from '@/membership/part-of-plus';
import { plateauView, recordStepView, trendView } from '@/records/analysis';
import { Figures, hasCode, HowItIsCounted, PeriodNotes } from '@/records/analysis-parts';
import { useExerciseAnalysis, type ExerciseAnalysis } from '@/records/api';
import { describeCompare, fromParams } from '@/records/period';
import { PeriodPicker } from '@/records/period-picker';
import { useExerciseLookup } from '@/training/api';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { DateTile } from '@/ui/game/rows';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';

/** How many records are listed before the rest is asked for. */
const LISTED = 10;

/**
 * One exercise in a period: its numbers next to another period's, which way it is going, and the day
 * every record was set. A part of HeroWeight Plus, like the analysis it is reached from.
 */
export default function ExerciseAnalysisScreen() {
  const params = useLocalSearchParams<{ id: string }>();
  const { id } = params;
  const membership = useMembership();
  const exercise = useExerciseLookup();
  const active = membership.data?.active ?? false;
  const [picked, setPicked] = useState(() => fromParams(params, dayOf(new Date())));
  const analysis = useExerciseAnalysis(id, picked, active);
  const name = analysis.data?.exerciseName ?? exercise(id)?.name ?? 'Exercise';

  if (!membership.data) {
    return membership.isError ? (
      <ErrorState error={membership.error} onRetry={() => membership.refetch()} />
    ) : (
      <Loading label="Loading the analysis" />
    );
  }
  if (!membership.data.shown) {
    return <Redirect href="/records" />;
  }
  if (!active || hasCode(analysis.error, 'membership_required')) {
    return (
      <Screen>
        <ScreenHeader title={name} backTo="/records" />
        <PartOfPlus
          icon="analysis"
          what="Training analysis"
          line="It compares any two periods of an exercise, and shows which way it is going."
        />
      </Screen>
    );
  }
  // The last session with it is gone.
  if (hasCode(analysis.error, 'exercise_not_done')) {
    return (
      <Screen>
        <ScreenHeader title={name} backTo="/analysis" />
        <Card size="flush">
          <EmptyState
            icon="analysis"
            title="Nothing to show yet"
            line="Finish a session with this exercise and it is shown here."
          />
        </Card>
      </Screen>
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title={name}
        subtitle={analysis.data && describeCompare(analysis.data)}
        backTo="/analysis"
      />
      <PeriodPicker value={picked} onChange={setPicked} />
      {analysis.data ? (
        // While other days are asked for, the old numbers stay and step back.
        <View className={`gap-6 ${analysis.isPlaceholderData ? 'opacity-50' : ''}`}>
          <Found analysis={analysis.data} />
        </View>
      ) : analysis.isError ? (
        <ErrorState error={analysis.error} onRetry={() => analysis.refetch()} />
      ) : (
        <Loading label="Loading the analysis" />
      )}
    </Screen>
  );
}

function Found({ analysis }: { analysis: ExerciseAnalysis }) {
  const { kind, trend, plateau, timesBodyweight } = analysis;
  const direction = trendView(trend);
  const standing = plateau && plateauView(plateau);
  return (
    <>
      <PeriodNotes {...analysis} />
      <Figures figures={analysis.figures} kind={kind} />

      <Section label="Where it is going">
        <Card size="flush">
          <ListRow
            leading={<IconTile name="chart" tone="primary" />}
            title={direction.title}
            titleLines={2}
            subtitle={direction.line}
          />
          {plateau && standing && (
            <>
              <Divider />
              <ListRow
                href={{ pathname: '/sessions/[id]', params: { id: plateau.workoutId } }}
                leading={<IconTile name="note" />}
                title={standing.title}
                titleLines={2}
                subtitle={standing.line}
              />
            </>
          )}
          {timesBodyweight !== undefined && (
            <>
              <Divider />
              <ListRow
                leading={<IconTile name="bodyweight" />}
                title={`${timesBodyweight}× body weight`}
                subtitle="The best estimate of the period, next to what you weigh today. Only you see this."
              />
            </>
          )}
          <Divider />
          <ListRow
            href={{ pathname: '/records/[id]', params: { id: analysis.exerciseId } }}
            leading={<IconTile name="chart" />}
            title="Charts and sessions"
          />
        </Card>
      </Section>

      <RecordsOverTime analysis={analysis} />
      <HowItIsCounted
        explain={
          kind === 'WEIGHTS'
            ? ['counts', 'volume', 'average', 'estimate', 'trend', 'plateau']
            : ['counts', 'trend', 'plateau']
        }
      />
    </>
  );
}

/** Every time a best fell, of every measure, the latest first. The period has no say in it. */
function RecordsOverTime({ analysis: { records, kind } }: { analysis: ExerciseAnalysis }) {
  const [all, setAll] = useState(false);
  const listed = all ? records : records.slice(0, LISTED);
  return (
    <Section label="Records" note="Of all time">
      <Card size="flush">
        {listed.map((step, index) => (
          <Fragment key={`${step.workoutId}-${step.measure}`}>
            {index > 0 && <Divider />}
            <ListRow
              href={{ pathname: '/sessions/[id]', params: { id: step.workoutId } }}
              leading={<DateTile date={step.at} />}
              {...recordStepView(step, kind)}
            />
          </Fragment>
        ))}
      </Card>
      {listed.length < records.length && (
        <Button variant="secondary" onPress={() => setAll(true)}>
          <ButtonText>Show all {formatCount(records.length, 'record')}</ButtonText>
        </Button>
      )}
    </Section>
  );
}
