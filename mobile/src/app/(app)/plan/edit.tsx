import { useForm } from '@tanstack/react-form';
import { Redirect, router } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { formatDuration, formatNumber } from '@/lib/format';
import { useDeletePlan, useExerciseLookup, useSavePlan } from '@/training/api';
import { kindOf } from '@/training/labels';
import {
  draftExercises,
  moveDraftExercise,
  removeDraftExercise,
  stepDraftTarget,
  TARGET_LIMITS,
  usePlanDraft,
  type PlanDraft,
} from '@/training/plan-draft';
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState } from '@/ui/states';
import { Stepper } from '@/ui/stepper';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

function validateName(value: string): string | undefined {
  const name = value.trim();
  if (!name) {
    return 'Give the workout a name';
  }
  return name.length <= 60 ? undefined : 'Use at most 60 characters';
}

/**
 * Makes a planned workout or changes one. The draft is opened by the screen that leads here and
 * held in `plan-draft.ts`, so the exercise list can add to it. Nothing is saved before `Save`.
 * Saving works without a connection: the plan is then kept on the phone and sent later, and the
 * list says so.
 */
export default function EditPlanScreen() {
  const draft = usePlanDraft();
  const save = useSavePlan();
  const form = useForm({
    defaultValues: { name: draft?.name ?? '' },
    onSubmit: async ({ value }) => {
      if (!draft) {
        return;
      }
      await save
        .mutateAsync({ id: draft.id, name: value.name.trim(), exercises: draftExercises(draft) })
        .then(() => (router.canGoBack() ? router.back() : router.replace('/workouts')))
        .catch(() => undefined);
    },
  });

  if (!draft) {
    // Opened without a draft: by a reload in the browser, for one.
    return <Redirect href="/workouts" />;
  }

  return (
    <Screen>
      <ScreenHeader title={draft.saved ? 'Edit workout' : 'New workout'} backTo="/workouts" />

      <form.Field name="name" validators={{ onSubmit: ({ value }) => validateName(value) }}>
        {(field) => (
          <TextField
            field={field}
            label="Name"
            placeholder="Push day"
            serverError={fieldError(save.error, 'name')}
            autoCapitalize="sentences"
          />
        )}
      </form.Field>

      <Section label="Exercises">
        {draft.exercises.length === 0 && (
          <Card size="flush">
            <EmptyState
              icon="workouts"
              title="No exercises yet"
              line="A workout needs at least one."
            />
          </Card>
        )}
        {draft.exercises.map((line, index) => (
          <DraftLine
            key={line.key}
            line={line}
            first={index === 0}
            last={index === draft.exercises.length - 1}
          />
        ))}
        <Button variant="secondary" onPress={() => router.push('/exercises?for=plan')}>
          <ButtonIcon as={iconFor('add')} />
          <ButtonText>Add exercise</ButtonText>
        </Button>
      </Section>

      <ErrorNotice error={formError(save.error)} />

      <View className="gap-2">
        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <SubmitButton
              submitting={submitting}
              isDisabled={submitting || draft.exercises.length === 0}
              onPress={() => form.handleSubmit()}>
              Save workout
            </SubmitButton>
          )}
        </form.Subscribe>
        {draft.saved && <DeletePlan planId={draft.id} />}
      </View>
    </Screen>
  );
}

type DraftLineProps = {
  line: PlanDraft['exercises'][number];
  /** It is at the top of the list, or at the foot: it cannot move further that way. */
  first: boolean;
  last: boolean;
};

/**
 * One exercise of the draft, with its targets to step up and down, and its place in the workout
 * to move. A workout is logged in the order of its plan.
 */
function DraftLine({ line, first, last }: DraftLineProps) {
  const exercise = useExerciseLookup()(line.exerciseId);
  const name = exercise?.name ?? 'Exercise';
  const amount = line.targetSeconds !== undefined ? 'seconds' : 'reps';
  const amountValue = line.targetSeconds ?? line.targetReps ?? 0;

  return (
    <Card>
      <View className="flex-row items-center gap-3">
        <IconTile name={kindOf(exercise).icon} />
        <Text variant="strong" numberOfLines={1} className="min-w-0 flex-1">
          {name}
        </Text>
        <Button
          variant="ghost"
          size="sm"
          aria-label={`Move ${name} up`}
          isDisabled={first}
          onPress={() => moveDraftExercise(line.key, -1)}>
          <ButtonIcon as={iconFor('moveUp')} />
        </Button>
        <Button
          variant="ghost"
          size="sm"
          aria-label={`Move ${name} down`}
          isDisabled={last}
          onPress={() => moveDraftExercise(line.key, 1)}>
          <ButtonIcon as={iconFor('moveDown')} />
        </Button>
        <Button
          variant="ghost"
          size="sm"
          aria-label={`Remove ${name}`}
          onPress={() => removeDraftExercise(line.key)}>
          <ButtonIcon as={iconFor('remove')} />
        </Button>
      </View>
      <View className="flex-row gap-3">
        <Stepper
          label="Sets"
          decreaseLabel="Fewer sets"
          increaseLabel="More sets"
          value={formatNumber(line.targetSets)}
          canDecrease={line.targetSets > TARGET_LIMITS.sets.min}
          canIncrease={line.targetSets < TARGET_LIMITS.sets.max}
          onDecrease={() => stepDraftTarget(line.key, 'sets', -1)}
          onIncrease={() => stepDraftTarget(line.key, 'sets', 1)}
        />
        <Stepper
          label={amount === 'seconds' ? 'Time' : 'Reps'}
          decreaseLabel={amount === 'seconds' ? 'Less time' : 'Fewer reps'}
          increaseLabel={amount === 'seconds' ? 'More time' : 'More reps'}
          value={amount === 'seconds' ? formatDuration(amountValue) : formatNumber(amountValue)}
          canDecrease={amountValue > TARGET_LIMITS[amount].min}
          canIncrease={amountValue < TARGET_LIMITS[amount].max}
          onDecrease={() => stepDraftTarget(line.key, amount, -1)}
          onIncrease={() => stepDraftTarget(line.key, amount, 1)}
        />
      </View>
    </Card>
  );
}

function DeletePlan({ planId }: { planId: string }) {
  const [confirming, setConfirming] = useState(false);
  const remove = useDeletePlan();
  const close = () => setConfirming(false);

  return (
    <>
      <Button variant="ghost" onPress={() => setConfirming(true)}>
        <ButtonIcon as={iconFor('delete')} className="text-destructive" />
        <ButtonText className="text-destructive">Delete workout</ButtonText>
      </Button>

      <AlertDialog isOpen={confirming} onClose={close} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">Delete this workout?</Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <Text className="text-muted-foreground">
              The plan is deleted. Sessions you logged with it stay in your history.
            </Text>
          </AlertDialogBody>
          <ErrorNotice error={remove.error} />
          <AlertDialogFooter>
            <Button
              variant="secondary"
              className="flex-1"
              isDisabled={remove.isPending}
              onPress={close}>
              <ButtonText>Keep it</ButtonText>
            </Button>
            <SubmitButton
              variant="destructive"
              className="flex-1"
              submitting={remove.isPending}
              onPress={() =>
                remove.mutate(planId, { onSuccess: () => router.dismissTo('/workouts') })
              }>
              Delete
            </SubmitButton>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}
