import { router, useLocalSearchParams } from 'expo-router';
import { Fragment } from 'react';
import { View } from 'react-native';

import { useExerciseLookup, usePlans } from '@/training/api';
import { kindOf } from '@/training/labels';
import { beginPlanDraft } from '@/training/plan-draft';
import { startWorkout, useTraining } from '@/training/store';
import { describeTarget } from '@/training/workout';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/** One planned workout: what is in it, and the buttons to start it or change it. */
export default function PlanScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const plans = usePlans();
  const training = useTraining();
  const exercise = useExerciseLookup();

  if (!plans.data) {
    return plans.isError ? (
      <ErrorState error={plans.error} onRetry={() => plans.refetch()} />
    ) : (
      <Loading label="Loading the workout" />
    );
  }
  const plan = plans.data.find((candidate) => candidate.id === id);
  if (!plan) {
    // Deleted here a moment ago, or on another device.
    return (
      <Screen>
        <ScreenHeader title="Workout" backTo="/workouts" />
        <Card size="flush">
          <EmptyState icon="workouts" title="This workout no longer exists" />
        </Card>
      </Screen>
    );
  }

  const busy = Boolean(training.active);
  return (
    <Screen>
      <ScreenHeader title={plan.name} backTo="/workouts" />

      <View className="gap-2">
        <Button
          isDisabled={!training.loaded || busy}
          onPress={() => {
            if (startWorkout(plan)) {
              router.replace('/session');
            }
          }}>
          <ButtonIcon as={iconFor('train')} />
          <ButtonText>Start workout</ButtonText>
        </Button>
        {busy && (
          <Text variant="muted" className="px-1">
            Finish the workout you are logging before you start another.
          </Text>
        )}
      </View>

      <Section label="Exercises">
        <Card size="flush">
          {plan.exercises.map((planned, index) => {
            const known = exercise(planned.exerciseId);
            return (
              <Fragment key={`${index}-${planned.exerciseId}`}>
                {index > 0 && <Divider />}
                <ListRow
                  leading={<IconTile name={kindOf(known).icon} />}
                  title={known?.name ?? 'Exercise'}
                  subtitle={describeTarget(planned)}
                />
              </Fragment>
            );
          })}
        </Card>
      </Section>

      <Button
        variant="secondary"
        onPress={() => {
          beginPlanDraft(plan);
          router.push('/plan/edit');
        }}>
        <ButtonIcon as={iconFor('edit')} />
        <ButtonText>Edit workout</ButtonText>
      </Button>
    </Screen>
  );
}
