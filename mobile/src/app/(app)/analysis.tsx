import { Link, Redirect } from 'expo-router';
import { Fragment, useState } from 'react';
import { View } from 'react-native';

import { dayOf } from '@/lib/days';
import { formatCount, formatDuration, joinMeta } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { PartOfPlus } from '@/membership/part-of-plus';
import {
  countChange,
  describeDays,
  frequencyView,
  inBodyOrder,
  muscleName,
  muscleSessions,
  muscleSets,
} from '@/records/analysis';
import { Figures, hasCode, HowItIsCounted, PeriodNotes } from '@/records/analysis-parts';
import {
  useTrainingAnalysis,
  type Muscle,
  type MuscleAnalysis,
  type TrainingAnalysis,
} from '@/records/api';
import { formatHistoryDay } from '@/records/history';
import { describeCompare, lastMonth, toParams, type Picked } from '@/records/period';
import { PeriodPicker } from '@/records/period-picker';
import { BodyMap } from '@/ui/body-map';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { DateTile } from '@/ui/game/rows';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';
import { TrainingCalendar } from '@/ui/training-calendar';

/** How many exercises are listed before the rest is asked for. */
const LISTED = 8;

/**
 * What all of the training in a period comes to, next to another period: the numbers, the days, the
 * muscles and the exercises. A part of HeroWeight Plus: the backend decides, and somebody without it
 * is told so here.
 */
export default function AnalysisScreen() {
  const membership = useMembership();
  const active = membership.data?.active ?? false;
  const [picked, setPicked] = useState(() => lastMonth(dayOf(new Date())));
  const analysis = useTrainingAnalysis(picked, active);

  if (!membership.data) {
    return membership.isError ? (
      <ErrorState error={membership.error} onRetry={() => membership.refetch()} />
    ) : (
      <Loading label="Loading the analysis" />
    );
  }
  if (!membership.data.shown) {
    return <Redirect href="/progress" />;
  }
  if (!active || hasCode(analysis.error, 'membership_required')) {
    return (
      <Screen>
        <ScreenHeader title="Training analysis" backTo="/progress" />
        <PartOfPlus
          icon="analysis"
          what="Training analysis"
          line="It compares any two periods, and shows which muscles you trained and where an exercise is going."
        />
      </Screen>
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title="Training analysis"
        subtitle={analysis.data && describeCompare(analysis.data)}
        backTo="/progress"
      />
      <PeriodPicker value={picked} onChange={setPicked} />
      {analysis.data ? (
        // While other days are asked for, the old numbers stay and step back.
        <View className={`gap-6 ${analysis.isPlaceholderData ? 'opacity-50' : ''}`}>
          <Found analysis={analysis.data} picked={picked} />
        </View>
      ) : analysis.isError ? (
        <ErrorState error={analysis.error} onRetry={() => analysis.refetch()} />
      ) : (
        <Loading label="Loading the analysis" />
      )}
    </Screen>
  );
}

function Found({ analysis, picked }: { analysis: TrainingAnalysis; picked: Picked }) {
  if (!analysis.firstDay) {
    return (
      <Card size="flush">
        <EmptyState
          icon="analysis"
          title="Nothing to show yet"
          line="Finish a session and what it comes to is shown here."
        />
      </Card>
    );
  }
  return (
    <>
      <PeriodNotes {...analysis} firstDay={analysis.firstDay} />
      <Figures figures={analysis.figures} />
      <DaysTrained analysis={analysis} />
      <Muscles muscles={inBodyOrder(analysis.muscles)} picked={picked} />
      {analysis.exercises.length > 0 && <Exercises analysis={analysis} picked={picked} />}
      <HowItIsCounted explain={['counts', 'volume', 'length', 'muscles', 'body']} />
    </>
  );
}

/** The days of the period with the ones that were trained, and the sessions of the one that is picked. */
function DaysTrained({ analysis }: { analysis: TrainingAnalysis }) {
  const { sessions, period, weeks, weeksTrained } = analysis;
  const days = [...new Set(sessions.map((session) => session.day))];
  const [touched, setTouched] = useState<string>();
  // Until a day is picked it is the latest, also when the period no longer has the one that was.
  const selected = touched && days.includes(touched) ? touched : days[days.length - 1];
  return (
    <Section label="Days trained" note={`${weeksTrained} of ${formatCount(weeks, 'week')}`}>
      <Card size="flush">
        <View className="p-4">
          <TrainingCalendar
            span={period}
            trained={days}
            selected={selected}
            onSelect={setTouched}
            label={describeDays(days, weeks, weeksTrained)}
          />
        </View>
        {sessions
          .filter((session) => session.day === selected)
          .map((session) => (
            <Fragment key={session.workoutId}>
              <Divider />
              <ListRow
                href={{ pathname: '/sessions/[id]', params: { id: session.workoutId } }}
                leading={<DateTile date={session.at} />}
                title={formatHistoryDay(session.at)}
                subtitle={joinMeta(
                  formatCount(session.sets, 'set'),
                  formatDuration(session.minutes * 60)
                )}
              />
            </Fragment>
          ))}
      </Card>
    </Section>
  );
}

/** The muscles on a body, what is behind the one that is picked, and all of them as a list. */
function Muscles({ muscles, picked }: { muscles: MuscleAnalysis[]; picked: Picked }) {
  const [touched, setTouched] = useState<string>();
  // Until one is picked it is the one with the most direct sets.
  const selected =
    muscles.find((one) => one.muscle === touched) ??
    muscles.reduce((most, one) => (one.directSets > most.directSets ? one : most));
  return (
    <>
      <Section label="Muscles" note="Touch one">
        <Card size="flush">
          <View className="p-4">
            <BodyMap
              muscles={muscles.map((one) => ({
                muscle: one.muscle,
                direct: one.directSets,
                indirect: one.indirectSets,
              }))}
              selected={selected.muscle}
              onSelect={setTouched}
            />
          </View>
          <Divider />
          <MuscleDetail muscle={selected} picked={picked} />
        </Card>
      </Section>

      <Section label="Every muscle" note="Change in direct sets">
        <Card size="flush">
          {muscles.map((one, index) => (
            <Fragment key={one.muscle}>
              {index > 0 && <Divider />}
              <ListRow
                href={setsOf(one.muscle, picked)}
                title={muscleName(one.muscle)}
                subtitle={muscleSets(one)}
                trailing={
                  <Text variant="strong" className="tabular-nums">
                    {countChange(one.directSets, one.directSetsBefore)}
                  </Text>
                }
              />
            </Fragment>
          ))}
        </Card>
      </Section>
    </>
  );
}

function MuscleDetail({ muscle, picked }: { muscle: MuscleAnalysis; picked: Picked }) {
  const { exercises, directSetsBefore, indirectSetsBefore } = muscle;
  return (
    <View className="gap-3 p-4" accessibilityLiveRegion="polite">
      <View className="gap-0.5">
        <Text variant="heading">{muscleName(muscle.muscle)}</Text>
        <Text className="tabular-nums">{muscleSets(muscle)}</Text>
        <Text variant="muted" className="tabular-nums">
          Before: {muscleSets({ directSets: directSetsBefore, indirectSets: indirectSetsBefore })}
        </Text>
        <Text variant="muted" className="tabular-nums">
          {muscleSessions(muscle)}
        </Text>
      </View>
      {exercises.length > 0 && (
        <>
          <View className="gap-1">
            {exercises.map((exercise) => (
              <View key={exercise.exerciseId} className="flex-row items-baseline gap-3">
                <Text className="min-w-0 flex-1">{exercise.exerciseName}</Text>
                <Text variant="muted" className="tabular-nums">
                  {joinMeta(formatCount(exercise.sets, 'set'), !exercise.direct && 'indirect')}
                </Text>
              </View>
            ))}
          </View>
          <Link href={setsOf(muscle.muscle, picked)} asChild>
            <Button variant="secondary">
              <ButtonText>See every set</ButtonText>
            </Button>
          </Link>
        </>
      )}
    </View>
  );
}

function setsOf(muscle: Muscle, picked: Picked) {
  return {
    pathname: '/analysis/muscles/[muscle]',
    params: { ...toParams(picked), muscle },
  } as const;
}

/** How often each exercise was done. Each opens what its own sessions say about the same days. */
function Exercises({ analysis, picked }: { analysis: TrainingAnalysis; picked: Picked }) {
  const [all, setAll] = useState(false);
  const listed = all ? analysis.exercises : analysis.exercises.slice(0, LISTED);
  return (
    <Section label="Exercises" note="Most often first">
      <Card size="flush">
        {listed.map((exercise, index) => (
          <Fragment key={exercise.exerciseId}>
            {index > 0 && <Divider />}
            <ListRow
              href={{
                pathname: '/analysis/[id]',
                params: { ...toParams(picked), id: exercise.exerciseId },
              }}
              {...frequencyView(exercise)}
            />
          </Fragment>
        ))}
      </Card>
      {listed.length < analysis.exercises.length && (
        <Button variant="secondary" onPress={() => setAll(true)}>
          <ButtonText>Show all {formatCount(analysis.exercises.length, 'exercise')}</ButtonText>
        </Button>
      )}
    </Section>
  );
}
