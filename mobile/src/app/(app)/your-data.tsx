import { useForm } from '@tanstack/react-form';
import { useState } from 'react';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useMeta } from '@/api/meta';
import { useMe, type Me } from '@/auth/api';
import { useCoach, useWithdrawFromAi } from '@/coach/api';
import { useDownloadMyData, useRemoveBodyweight, useSetBodyweight } from '@/legal/api';
import { openLegal, writeTo } from '@/legal/links';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { CheckRow } from '@/ui/check-row';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

/**
 * What a player can do about the data HeroWeight keeps on them: take a copy, tell or take back
 * their body weight, stop using the AI, read the privacy policy and the terms, and find who to write to. Deleting
 * the account is on the Account screen, where the rest of the account is.
 */
export default function YourDataScreen() {
  const me = useMe();
  const meta = useMeta();
  if (!me.data) {
    return null; // the layout above only renders this screen once the account has loaded
  }

  return (
    <Screen>
      <ScreenHeader
        title="Your data"
        subtitle="What HeroWeight keeps about you is yours to see, to take with you and to have erased."
        backTo="/settings"
      />

      <CopySection />
      <BodyweightSection key={me.data.bodyweightKg ?? 'none'} user={me.data} />
      <AiSection />

      <Section label="To read">
        <Card size="flush">
          <ListRow
            onPress={() => openLegal('privacy')}
            leading={<IconTile name="privacy" />}
            title="Privacy policy"
            subtitle="What is kept, why, and for how long"
          />
          <Divider />
          <ListRow
            onPress={() => openLegal('terms')}
            leading={<IconTile name="document" />}
            title="Terms of use"
            subtitle="What you agreed to when you signed up"
          />
          <Divider />
          <ListRow
            onPress={() => openLegal('delete-account')}
            leading={<IconTile name="delete" />}
            title="Deleting your account"
            subtitle="What is erased, and when. You delete it under Account"
          />
          <Divider />
          <ListRow
            onPress={() => openLegal('support')}
            leading={<IconTile name="help" />}
            title="Help and contact"
            subtitle={meta.data?.contactEmail}
          />
        </Card>
        {meta.data && (
          <Button variant="secondary" onPress={() => writeTo(meta.data.contactEmail)}>
            <ButtonIcon as={iconFor('email')} />
            <ButtonText>Write to us</ButtonText>
          </Button>
        )}
      </Section>
    </Screen>
  );
}

/** The player's own copy of everything, as one file. */
function CopySection() {
  const download = useDownloadMyData();
  return (
    <Section label="Your copy">
      <Card className="gap-3">
        <Text className="text-muted-foreground">
          One file with everything HeroWeight keeps about your account: your sessions and sets, XP,
          quests, records, posts and the rest. It is in a format other programs can read.
        </Text>
        <ErrorNotice error={download.error} />
        <SubmitButton variant="secondary" submitting={download.isPending} onPress={() => download.mutate()}>
          {download.isSuccess ? 'Download it again' : 'Download your data'}
        </SubmitButton>
      </Card>
    </Section>
  );
}

/** Takes back the agreement that workouts are built with AI. Only there for a player who gave it. */
function AiSection() {
  const coach = useCoach();
  const withdraw = useWithdrawFromAi();
  if (!coach.data?.consented) {
    return null;
  }
  return (
    <Section label="Workouts built with AI">
      <Card className="gap-3">
        <Text className="text-muted-foreground">
          You agreed to your requests, and which exercises you did lately, being sent to Anthropic. Take it
          back, and nothing more is sent. What you asked for and what was built is removed here at once.
          Workouts you saved stay.
        </Text>
        <ErrorNotice error={withdraw.error} />
        <SubmitButton
          variant="secondary"
          submitting={withdraw.isPending}
          onPress={() => withdraw.mutate()}>
          Take it back
        </SubmitButton>
      </Card>
    </Section>
  );
}

function validateKg(value: string): string | undefined {
  const kg = Number(value.replace(',', '.'));
  if (!/^\d{2,3}([.,]\d)?$/.test(value.trim()) || kg < 30 || kg > 300) {
    return 'Enter your weight in kilograms, such as 82.5';
  }
  return undefined;
}

/**
 * The one thing about the body HeroWeight keeps, and only for a player who chooses to tell it. The
 * first time it is saved the player agrees to it being kept; removing it takes that back.
 */
function BodyweightSection({ user }: { user: Me }) {
  const save = useSetBodyweight();
  const remove = useRemoveBodyweight();
  const told = user.bodyweightKg !== undefined;
  const [agreed, setAgreed] = useState(false);
  const [attempted, setAttempted] = useState(false);
  const form = useForm({
    defaultValues: { kg: told ? String(user.bodyweightKg) : '' },
    onSubmit: async ({ value }) => {
      if (!told && !agreed) {
        return; // said under the box
      }
      await save
        .mutateAsync({ kg: Number(value.kg.trim().replace(',', '.')), consent: true })
        .catch(() => undefined);
    },
  });

  return (
    <Section label="Body weight">
      <Card className="gap-4">
        <Text className="text-muted-foreground">
          Optional. With it, your records show each lift next to your own weight, and leaderboards
          can later rank lifts in weight classes. Nobody else is shown the number.
        </Text>
        <form.Field name="kg" validators={{ onSubmit: ({ value }) => validateKg(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Your weight in kg"
              placeholder="82.5"
              keyboardType="decimal-pad"
              serverError={fieldError(save.error, 'kg')}
            />
          )}
        </form.Field>
        {!told && (
          <CheckRow
            checked={agreed}
            onChange={setAgreed}
            label="I agree to HeroWeight keeping my body weight"
            error={attempted && !agreed ? 'Agree to save your weight' : undefined}>
            <Text>
              I agree to HeroWeight keeping my body weight for this. I can remove it here at any time.
            </Text>
          </CheckRow>
        )}

        <ErrorNotice error={formError(save.error) ?? remove.error} />

        <View className="flex-row gap-3">
          {told && (
            <SubmitButton
              variant="secondary"
              className="flex-1"
              submitting={remove.isPending}
              onPress={() => remove.mutate()}>
              Remove
            </SubmitButton>
          )}
          <form.Subscribe selector={(state) => state.isSubmitting}>
            {(submitting) => (
              <SubmitButton
                className="flex-1"
                submitting={submitting}
                onPress={() => {
                  setAttempted(true);
                  form.handleSubmit();
                }}>
                {save.isSuccess && !submitting ? 'Saved' : 'Save'}
              </SubmitButton>
            )}
          </form.Subscribe>
        </View>
      </Card>
    </Section>
  );
}
