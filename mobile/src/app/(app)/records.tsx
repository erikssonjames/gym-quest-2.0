import { Fragment } from 'react';

import { useMembership } from '@/membership/api';
import { useRecords } from '@/records/api';
import { recordView } from '@/records/labels';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { RecordRow } from '@/ui/game/rows';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';

/**
 * The player's personal records: their best set of every exercise they have done, by each measure
 * the exercise has, the exercise with the latest record first. The backend works them out from the
 * sessions that count, so a deleted session takes its records with it. An exercise that has a
 * leaderboard links to it, and each links to its history where HeroWeight Plus is on offer.
 */
export default function RecordsScreen() {
  const records = useRecords();
  const membership = useMembership();

  if (!records.data) {
    return records.isError ? (
      <ErrorState error={records.error} onRetry={() => records.refetch()} />
    ) : (
      <Loading label="Loading your records" />
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title="Personal records"
        subtitle="Your best set of every exercise."
        backTo="/progress"
      />

      {records.data.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="personalRecord"
            title="No records yet"
            line="Finish a session and your best sets are listed here."
          />
        </Card>
      )}

      {records.data.map((exercise) => (
        <Section key={exercise.exerciseId} label={exercise.exerciseName}>
          <Card size="flush">
            {exercise.records.map((record, index) => (
              <Fragment key={record.measure}>
                {index > 0 && <Divider />}
                <RecordRow {...recordView(record, exercise.kind)} />
              </Fragment>
            ))}
            {membership.data?.shown && (
              <>
                <Divider />
                <ListRow
                  href={{ pathname: '/records/[id]', params: { id: exercise.exerciseId } }}
                  leading={<IconTile name="chart" />}
                  title="History"
                  subtitle={membership.data.active ? undefined : 'Part of HeroWeight Plus'}
                />
              </>
            )}
            {exercise.boardId && (
              <>
                <Divider />
                <ListRow
                  href={{ pathname: '/leaderboards/[id]', params: { id: exercise.boardId } }}
                  leading={<IconTile name="leaderboard" />}
                  title="Leaderboard"
                />
              </>
            )}
          </Card>
        </Section>
      ))}
    </Screen>
  );
}
