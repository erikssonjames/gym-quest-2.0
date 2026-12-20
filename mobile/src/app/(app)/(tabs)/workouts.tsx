import { router } from 'expo-router';
import { Fragment } from 'react';
import { View } from 'react-native';

import { useCoach } from '@/coach/api';
import { formatCount } from '@/lib/format';
import { Badge, BadgeIcon, BadgeText } from '@/ui/badge';
import { usePlans } from '@/training/api';
import { beginPlanDraft } from '@/training/plan-draft';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * Workouts: the plans the player has saved, and the ways to make another. A plan that was saved
 * without a connection is listed at once, marked as not synced until the backend has it.
 */
export default function WorkoutsScreen() {
  const plans = usePlans();
  const coach = useCoach();

  return (
    <Screen>
      <ScreenHeader title="Workouts" />

      <Button
        onPress={() => {
          beginPlanDraft();
          router.push('/plan/edit');
        }}>
        <ButtonIcon as={iconFor('add')} />
        <ButtonText>New workout</ButtonText>
      </Button>
      {coach.data?.available && (
        <Button variant="secondary" onPress={() => router.push('/plan/build')}>
          <ButtonIcon as={iconFor('ai')} />
          <ButtonText>Build with AI</ButtonText>
        </Button>
      )}

      {/* A failed refresh is only worth mentioning when there is no older list to show. */}
      <ErrorNotice error={plans.data ? undefined : plans.error} />

      {!plans.isError || plans.data ? (
        <Card size="flush">
          {plans.isPending && (
            <View className="min-h-16 justify-center px-4 py-3">
              <Text variant="muted">Loading…</Text>
            </View>
          )}
          {plans.data?.length === 0 && (
            <EmptyState
              icon="workouts"
              title="No workouts yet"
              line="Workouts you plan show up here."
            />
          )}
          {plans.data?.map((plan, index) => (
            <Fragment key={plan.id}>
              {index > 0 && <Divider />}
              <ListRow
                href={{ pathname: '/plan/[id]', params: { id: plan.id } }}
                leading={<IconTile name="workouts" tone="primary" />}
                title={plan.name}
                subtitle={formatCount(plan.exercises.length, 'exercise')}
                trailing={
                  plan.waiting ? (
                    <Badge variant="neutral">
                      <BadgeIcon as={iconFor('notSynced')} />
                      <BadgeText>{plan.problem ? 'Not saved' : 'Not synced'}</BadgeText>
                    </Badge>
                  ) : undefined
                }
              />
            </Fragment>
          ))}
        </Card>
      ) : null}
    </Screen>
  );
}
