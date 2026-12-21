import { router } from 'expo-router';
import { View } from 'react-native';

import { acknowledgeRestored, useSession } from '@/auth/session';
import { formatCount, formatLongDate, formatTime, joinMeta } from '@/lib/format';
import { PlayerLevelCard } from '@/progression/player-level-card';
import { useQuests } from '@/quests/api';
import { RewardsToClaim, TodaysQuests } from '@/quests/todays-quests';
import { useSessions } from '@/training/sessions';
import { startWorkout, useTraining } from '@/training/store';
import type { LocalWorkout } from '@/training/workout';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { StreakChip } from '@/ui/game/chips';
import { ListRow } from '@/ui/list-row';
import { Screen, Section, TopBar } from '@/ui/screen';
import { SessionList } from '@/ui/session-list';
import { Text } from '@/ui/text';

/** How many finished workouts Train shows before pointing at the full list. */
const RECENT = 5;

/**
 * Train: where a workout starts. The order is fixed by the design system: header with the date and
 * the streak, level card, the rewards that wait to be claimed, `Start workout`, today's quests,
 * recent sessions. The streak and the
 * quests are the backend's to count, so they are left out until it has answered once.
 */
export default function TrainScreen() {
  const session = useSession();
  const training = useTraining();
  const { sessions, history } = useSessions();
  const hasMore = sessions.length > RECENT || history.hasNextPage;
  const quests = useQuests();

  return (
    <Screen
      header={
        <TopBar
          title="Train"
          subtitle={formatLongDate(new Date())}
          actions={quests.data && <StreakChip weeks={quests.data.streakWeeks} />}
        />
      }>

      <PlayerLevelCard />

      <RewardsToClaim />

      {session.status === 'signedIn' && session.restored && (
        <Card>
          <View className="flex-row items-center gap-3">
            <IconTile name="done" tone="success" />
            <View className="flex-1 gap-0.5">
              <Text variant="strong">Welcome back</Text>
              <Text variant="muted">Signing in cancelled the deletion of your account.</Text>
            </View>
          </View>
          <Button variant="secondary" onPress={acknowledgeRestored}>
            <ButtonText>OK</ButtonText>
          </Button>
        </Card>
      )}

      {training.active ? (
        <WorkoutInProgress workout={training.active} />
      ) : (
        <Button
          isDisabled={!training.loaded}
          onPress={() => {
            if (startWorkout()) {
              router.push('/session');
            }
          }}>
          <ButtonIcon as={iconFor('train')} />
          <ButtonText>Start workout</ButtonText>
        </Button>
      )}

      <TodaysQuests />

      <Section label="Recent sessions" icon="history">
        {/* A failed refresh is only worth mentioning when there is nothing older to show. */}
        <ErrorNotice error={sessions.length === 0 ? history.error : undefined} />
        {!(sessions.length === 0 && history.isError) && (
          <Card size="flush">
            <SessionList sessions={sessions.slice(0, RECENT)} loading={history.isPending}>
              {hasMore && (
                <>
                  <Divider />
                  <ListRow href="/history" title="All sessions" />
                </>
              )}
            </SessionList>
          </Card>
        )}
      </Section>
    </Screen>
  );
}

/** The workout being logged, with the way back into it. Takes the place of `Start workout`. */
function WorkoutInProgress({ workout }: { workout: LocalWorkout }) {
  return (
    <Card>
      <View className="flex-row items-center gap-3">
        <IconTile name="session" tone="primary" />
        <View className="min-w-0 flex-1 gap-0.5">
          <Text variant="strong" numberOfLines={1}>
            {workout.name ?? 'Freestyle session'}
          </Text>
          <Text variant="muted">
            {joinMeta(
              `Started ${formatTime(workout.startedAt)}`,
              formatCount(workout.sets.length, 'set')
            )}
          </Text>
        </View>
      </View>
      <Button onPress={() => router.push('/session')}>
        <ButtonIcon as={iconFor('train')} />
        <ButtonText>Continue workout</ButtonText>
      </Button>
    </Card>
  );
}
