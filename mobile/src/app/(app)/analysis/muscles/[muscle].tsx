import { Redirect, useLocalSearchParams } from 'expo-router';
import { Fragment, useState } from 'react';

import { dayOf } from '@/lib/days';
import { formatCount, joinMeta } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { PartOfPlus } from '@/membership/part-of-plus';
import { muscleName, muscleSets } from '@/records/analysis';
import { hasCode, HowItIsCounted } from '@/records/analysis-parts';
import { useMuscleSets, type Muscle, type MuscleSets } from '@/records/api';
import { formatHistoryDay } from '@/records/history';
import { describeSpan, fromParams } from '@/records/period';
import { useExerciseLookup } from '@/training/api';
import { describeSets } from '@/training/workout';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { DateTile } from '@/ui/game/rows';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';

/** How many sessions are added to the list at a time. */
const LISTED = 10;

/** Every set of a period that trained one muscle, session by session: what its numbers are made of. */
export default function MuscleSetsScreen() {
  const params = useLocalSearchParams<{ muscle: string }>();
  const { muscle } = params;
  const membership = useMembership();
  const active = membership.data?.active ?? false;
  const { period } = fromParams(params, dayOf(new Date()));
  // The address can name anything. The backend refuses a muscle it does not know.
  const sets = useMuscleSets(muscle as Muscle, period, active);

  if (!membership.data) {
    return membership.isError ? (
      <ErrorState error={membership.error} onRetry={() => membership.refetch()} />
    ) : (
      <Loading label="Loading the sets" />
    );
  }
  if (!membership.data.shown) {
    return <Redirect href="/progress" />;
  }
  if (!active || hasCode(sets.error, 'membership_required')) {
    return (
      <Screen>
        <ScreenHeader title={muscleName(muscle)} backTo="/progress" />
        <PartOfPlus
          icon="analysis"
          what="Training analysis"
          line="It shows which muscles you trained, and every set behind it."
        />
      </Screen>
    );
  }
  if (!sets.data) {
    return sets.isError ? (
      <ErrorState error={sets.error} onRetry={() => sets.refetch()} />
    ) : (
      <Loading label="Loading the sets" />
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title={muscleName(muscle)}
        subtitle={joinMeta(describeSpan(sets.data.period), muscleSets(sets.data))}
        backTo="/analysis"
      />
      {sets.data.sessions.length === 0 ? (
        <Card size="flush">
          <EmptyState
            icon="analysis"
            title="No sets on these days"
            line="Nothing you did then trains this muscle."
          />
        </Card>
      ) : (
        <Sessions sessions={sets.data.sessions} />
      )}
      <HowItIsCounted explain={['muscles', 'counts']} />
    </Screen>
  );
}

function Sessions({ sessions }: { sessions: MuscleSets['sessions'] }) {
  const exercise = useExerciseLookup();
  const [listed, setListed] = useState(LISTED);
  return (
    <Section label="Sessions" note={formatCount(sessions.length, 'session')}>
      {sessions.slice(0, listed).map((session) => (
        <Card key={session.workoutId} size="flush">
          <ListRow
            href={{ pathname: '/sessions/[id]', params: { id: session.workoutId } }}
            leading={<DateTile date={session.at} />}
            title={formatHistoryDay(session.at)}
          />
          {session.exercises.map((done) => (
            <Fragment key={done.exerciseId}>
              <Divider />
              <ListRow
                title={done.exerciseName}
                subtitle={joinMeta(
                  !done.direct && 'Indirect',
                  describeSets(
                    done.sets.map(({ seconds, ...set }) => ({ ...set, durationSeconds: seconds })),
                    exercise(done.exerciseId)?.kind ?? 'WEIGHTS'
                  )
                )}
              />
            </Fragment>
          ))}
        </Card>
      ))}
      {listed < sessions.length && (
        <Button variant="secondary" onPress={() => setListed(listed + LISTED)}>
          <ButtonText>Show more sessions</ButtonText>
        </Button>
      )}
    </Section>
  );
}
