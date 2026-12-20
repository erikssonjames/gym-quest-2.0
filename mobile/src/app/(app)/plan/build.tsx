import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { Fragment, useState } from 'react';
import { ActivityIndicator, View } from 'react-native';
import { useCSSVariable } from 'uniwind';

import { fieldError, formError } from '@/api/errors';
import {
  useAgreeToAi,
  useBuildWorkout,
  useCoach,
  useWorkoutDraft,
  type CoachState,
  type ProposedWorkout,
  type WorkoutDraft,
  type WorkoutRequest,
} from '@/coach/api';
import {
  EQUIPMENT,
  GOALS,
  MINUTES,
  pressEquipment,
  problemOf,
  triesLine,
  type Equipment,
} from '@/coach/labels';
import { openLegal } from '@/legal/links';
import { useMembership } from '@/membership/api';
import { AI_WORKOUTS } from '@/membership/plus';
import { useExerciseLookup } from '@/training/api';
import { equipmentLabel, kindOf } from '@/training/labels';
import { beginProposedDraft } from '@/training/plan-draft';
import { describeTarget } from '@/training/workout';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Badge, BadgeIcon, BadgeText } from '@/ui/badge';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { CheckRow } from '@/ui/check-row';
import { ChoiceChips } from '@/ui/choice-chips';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { Stepper } from '@/ui/stepper';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

const LONGEST_WISH = 300;

/**
 * Has a workout built by AI. The first time it says what is sent and asks for a yes. Then the player
 * says what they want, waits, and gets a proposal: to open in the plan editor, or to have changed.
 * The backend does the work, so leaving the screen meanwhile loses nothing.
 */
export default function BuildWorkoutScreen() {
  const coach = useCoach();
  // The draft on screen, or null once the player left it. Undefined before any was looked at.
  const [opened, setOpened] = useState<string | null>();
  // What was written last, to have it back when the AI came to nothing with it.
  const [wish, setWish] = useState('');

  if (!coach.data) {
    return coach.isError ? (
      <ErrorState error={coach.error} onRetry={() => coach.refetch()} />
    ) : (
      <Loading label="Loading" />
    );
  }
  const state = coach.data;
  if (opened === undefined && state.latest?.status === 'WORKING') {
    // Asked for before the screen was left. From here on it is the one on screen, also once it is done.
    setOpened(state.latest.id);
  }

  return (
    <Screen>
      <ScreenHeader
        title="Build with AI"
        subtitle={state.available && state.consented ? triesLine(state) : undefined}
        backTo="/workouts"
      />
      {!state.available ? (
        <Card size="flush">
          <EmptyState
            icon="ai"
            title="Not available right now"
            line="You can still make a workout yourself."
          />
        </Card>
      ) : !state.consented ? (
        <Consent />
      ) : opened ? (
        <Draft
          key={opened}
          id={opened}
          state={state}
          onOpen={setOpened}
          onAskAgain={() => setOpened(null)}
          onStartOver={() => {
            setWish('');
            setOpened(null);
          }}
        />
      ) : (
        <Request state={state} wish={wish} onWish={setWish} onOpen={setOpened} />
      )}
    </Screen>
  );
}

/** What is sent, to whom, and what never is. Nothing is sent before the player agrees to it. */
function Consent() {
  const agree = useAgreeToAi();
  const [checked, setChecked] = useState(false);
  const [attempted, setAttempted] = useState(false);

  return (
    <Card className="gap-4">
      <Text variant="heading">Before you start</Text>
      <Text>
        The workouts are built by Claude, an AI made by Anthropic, a company in the USA. To build one,
        HeroWeight sends it:
      </Text>
      <View className="gap-1">
        <Text>• What you ask for, with the words you write yourself</Text>
        <Text>• Which exercises you did in the last four weeks, and how many sets</Text>
      </View>
      <Text>
        It is never sent your name, your account, the weights you lift or your body weight. Anthropic deletes
        what it was sent within 30 days, unless it is flagged as misuse, and does not train its AI on it.
      </Text>
      <Text className="text-muted-foreground">
        An AI can be wrong. Look through a workout before you do it, and ask a doctor, not an AI, about
        pain or an injury.
      </Text>
      <CheckRow
        checked={checked}
        onChange={setChecked}
        label="I agree to this being sent to Anthropic"
        error={attempted && !checked ? 'Agree to have workouts built with AI' : undefined}>
        <Text>
          I agree to this being sent to Anthropic. I can take it back at any time under Profile, Your data.
        </Text>
      </CheckRow>
      <ErrorNotice error={agree.error} />
      <View className="gap-2">
        <SubmitButton
          submitting={agree.isPending}
          onPress={() => {
            setAttempted(true);
            if (checked) {
              agree.mutate();
            }
          }}>
          Agree
        </SubmitButton>
        <Button variant="ghost" onPress={() => openLegal('privacy')}>
          <ButtonText>Read the privacy policy</ButtonText>
        </Button>
      </View>
    </Card>
  );
}

type RequestProps = {
  state: CoachState;
  /** What the field starts with. */
  wish: string;
  onWish: (wish: string) => void;
  onOpen: (id: string) => void;
};

/** What the player wants. Without a try left it says so instead, and where there are more. */
function Request({ state, wish, onWish, onOpen }: RequestProps) {
  const build = useBuildWorkout();
  const last = state.latest;
  const form = useForm({
    defaultValues: {
      goal: last?.asked?.goal ?? ('GENERAL' as WorkoutRequest['goal']),
      minutes: last?.asked?.minutes ?? 45,
      equipment: last?.asked?.equipment ?? ([] as Equipment[]),
      wish,
    },
    onSubmit: async ({ value }) => {
      onWish(value.wish);
      await build
        .mutateAsync({ ...value, wish: value.wish.trim() || undefined })
        .then((draft) => onOpen(draft.id))
        .catch(() => undefined);
    },
  });

  return (
    <>
      {last?.workout && (
        <Card size="flush">
          <ListRow
            onPress={() => onOpen(last.id)}
            leading={<IconTile name="ai" tone="primary" />}
            title={last.workout.name}
            subtitle="The last one that was built"
          />
        </Card>
      )}

      {state.triesLeft === 0 ? (
        <NoTriesLeft renews={state.renews} />
      ) : (
        <>
          <form.Field name="goal">
            {(field) => (
              <ChoiceChips
                label="Goal"
                options={GOALS}
                chosen={[field.state.value]}
                onPress={field.handleChange}
              />
            )}
          </form.Field>
          <form.Field name="minutes">
            {(field) => (
              <Stepper
                label="Time"
                decreaseLabel="Less time"
                increaseLabel="More time"
                value={`${field.state.value} min`}
                canDecrease={field.state.value > MINUTES.min}
                canIncrease={field.state.value < MINUTES.max}
                onDecrease={() => field.handleChange(field.state.value - MINUTES.step)}
                onIncrease={() => field.handleChange(field.state.value + MINUTES.step)}
              />
            )}
          </form.Field>
          <form.Field name="equipment">
            {(field) => (
              <ChoiceChips
                multiple
                label="Equipment"
                hint="Leave it empty for a full gym"
                options={EQUIPMENT.map((value) => ({ value, label: equipmentLabel(value) }))}
                chosen={field.state.value}
                onPress={(value) => field.handleChange(pressEquipment(field.state.value, value))}
              />
            )}
          </form.Field>
          <form.Field name="wish">
            {(field) => (
              <TextField
                field={field}
                label="Anything else? (optional)"
                placeholder="Mostly legs, and no jumping"
                hint="It is sent to the AI as you write it, so leave out anything private."
                serverError={fieldError(build.error, 'wish')}
                maxLength={LONGEST_WISH}
                multiline
              />
            )}
          </form.Field>
          <ErrorNotice error={formError(build.error)} />
          <form.Subscribe selector={(current) => current.isSubmitting}>
            {(submitting) => (
              <SubmitButton submitting={submitting} onPress={() => form.handleSubmit()}>
                Build workout
              </SubmitButton>
            )}
          </form.Subscribe>
        </>
      )}
    </>
  );
}

function NoTriesLeft({ renews }: { renews: boolean }) {
  const membership = useMembership();
  // Those with the largest tier have nothing larger to be shown.
  const more = !renews || membership.data?.tier === 'PLUS';
  return (
    <>
      <Card size="flush">
        <EmptyState
          icon={renews ? 'ai' : 'membership'}
          title={renews ? 'You have used your workouts for now' : 'Your free tries are used'}
          line={
            !renews
              ? `Plus has ${AI_WORKOUTS.PLUS} workouts built with AI every 30 days, and Plus Max ${AI_WORKOUTS.MAX}.`
              : more
                ? `Plus Max has ${AI_WORKOUTS.MAX} workouts every 30 days. What you saved stays.`
                : 'What you saved stays, and you can always make one yourself.'
          }
        />
      </Card>
      {more && (
        <Button variant="secondary" onPress={() => router.push('/plus')}>
          <ButtonText>See HeroWeight Plus</ButtonText>
        </Button>
      )}
    </>
  );
}

type DraftProps = {
  id: string;
  state: CoachState;
  onOpen: (id: string) => void;
  /** Back to the form with what was written. */
  onAskAgain: () => void;
  /** Back to an empty form. */
  onStartOver: () => void;
};

/** One draft: being built, ready to look at, or come to nothing. */
function Draft({ id, state, onOpen, onAskAgain, onStartOver }: DraftProps) {
  const draft = useWorkoutDraft(id);
  if (!draft.data) {
    return draft.isError ? (
      <>
        <ErrorNotice error={draft.error} />
        <Button variant="secondary" onPress={onStartOver}>
          <ButtonText>Start over</ButtonText>
        </Button>
      </>
    ) : (
      <Building />
    );
  }
  if (draft.data.status === 'WORKING') {
    return <Building />;
  }
  if (!draft.data.workout) {
    const { title, line } = problemOf(draft.data);
    return (
      <>
        <Card size="flush">
          <EmptyState icon="ai" title={title} line={line} />
        </Card>
        <Button onPress={onAskAgain}>
          <ButtonText>Ask again</ButtonText>
        </Button>
      </>
    );
  }
  return (
    <Proposal
      draft={draft.data}
      workout={draft.data.workout}
      state={state}
      onOpen={onOpen}
      onStartOver={onStartOver}
    />
  );
}

function Building() {
  const color = useCSSVariable('--color-primary');
  return (
    <Card className="items-center gap-3 py-8" aria-live="polite">
      <ActivityIndicator color={typeof color === 'string' ? color : undefined} />
      <Text variant="strong">Building your workout</Text>
      <Text variant="muted" className="text-center">
        It usually takes less than half a minute. You can leave this screen, and it will be here when you
        come back.
      </Text>
    </Card>
  );
}

type ProposalProps = Omit<DraftProps, 'id' | 'onAskAgain'> & { draft: WorkoutDraft; workout: ProposedWorkout };

/** The workout the AI proposes, with what can be done about it. Nothing of it is saved yet. */
function Proposal({ draft, workout, state, onOpen, onStartOver }: ProposalProps) {
  const exercise = useExerciseLookup();
  const [changing, setChanging] = useState(false);

  return (
    <>
      <Card className="gap-2">
        <View className="flex-row items-center gap-3">
          <Text variant="heading" className="min-w-0 flex-1">
            {workout.name}
          </Text>
          <Badge variant="neutral">
            <BadgeIcon as={iconFor('ai')} />
            <BadgeText>Made by AI</BadgeText>
          </Badge>
        </View>
        {workout.why !== '' && <Text className="text-muted-foreground">{workout.why}</Text>}
      </Card>

      <Section label="Exercises">
        <Card size="flush">
          {workout.exercises.map((line, index) => {
            const known = exercise(line.exerciseId);
            return (
              <Fragment key={line.exerciseId}>
                {index > 0 && <Divider />}
                <ListRow
                  leading={<IconTile name={kindOf(known).icon} />}
                  title={known?.name ?? 'Exercise'}
                  subtitle={describeTarget(line)}
                />
              </Fragment>
            );
          })}
        </Card>
      </Section>

      {changing && draft.asked ? (
        <Change draftId={draft.id} asked={draft.asked} onOpen={onOpen} onCancel={() => setChanging(false)} />
      ) : (
        <View className="gap-2">
          <Button
            onPress={() => {
              beginProposedDraft(workout);
              // In place of this screen, so that saving leads to the workouts it is now among.
              router.replace('/plan/edit');
            }}>
            <ButtonIcon as={iconFor('edit')} />
            <ButtonText>Edit and save</ButtonText>
          </Button>
          {draft.asked && state.triesLeft > 0 && (
            <Button variant="secondary" onPress={() => setChanging(true)}>
              <ButtonText>Ask for a change</ButtonText>
            </Button>
          )}
          <Button variant="ghost" onPress={onStartOver}>
            <ButtonText>Start over</ButtonText>
          </Button>
        </View>
      )}
    </>
  );
}

type ChangeProps = {
  draftId: string;
  asked: NonNullable<WorkoutDraft['asked']>;
  onOpen: (id: string) => void;
  onCancel: () => void;
};

/** Another version of a proposal: the same request, with what should be different. It is a try of its own. */
function Change({ draftId, asked, onOpen, onCancel }: ChangeProps) {
  const build = useBuildWorkout();
  const form = useForm({
    defaultValues: { wish: '' },
    onSubmit: async ({ value }) => {
      await build
        .mutateAsync({ ...asked, wish: value.wish.trim(), changes: draftId })
        .then((draft) => onOpen(draft.id))
        .catch(() => undefined);
    },
  });

  return (
    <Card className="gap-4">
      <form.Field
        name="wish"
        validators={{ onSubmit: ({ value }) => (value.trim() ? undefined : 'Say what to change') }}>
        {(field) => (
          <TextField
            field={field}
            label="What should be different?"
            placeholder="Shorter, and something else for the back"
            serverError={fieldError(build.error, 'wish')}
            maxLength={LONGEST_WISH}
            multiline
          />
        )}
      </form.Field>
      <ErrorNotice error={formError(build.error)} />
      <View className="flex-row gap-3">
        <Button variant="secondary" className="flex-1" onPress={onCancel}>
          <ButtonText>Cancel</ButtonText>
        </Button>
        <form.Subscribe selector={(current) => current.isSubmitting}>
          {(submitting) => (
            <SubmitButton className="flex-1" submitting={submitting} onPress={() => form.handleSubmit()}>
              Build again
            </SubmitButton>
          )}
        </form.Subscribe>
      </View>
    </Card>
  );
}
