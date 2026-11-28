import { useForm } from '@tanstack/react-form';
import { View } from 'react-native';

import { IconTile, type IconName } from '@/ui/app-icon';
import { Badge, BadgeText } from '@/ui/badge';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { NoteList } from '@/ui/note-list';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

import { useAppeal, type Sanction, type SanctionKind } from './api';
import { appealOutcome, canAppeal, sanctionDates, sanctionTitle } from './labels';

const ICON: Record<SanctionKind, IconName> = {
  XP_REVERSAL: 'xp',
  LEADERBOARD_EXCLUSION: 'rank',
  BAN: 'ban',
};

type SanctionCardProps = {
  sanction: Sanction;
  /** Opens the session whose XP was taken back. Left out where the session cannot be opened. */
  onOpenSession?: (workoutId: string) => void;
};

/**
 * One sanction as its player reads it: what was done, since when, why, and where their appeal
 * stands. While they can still appeal, the card holds the form for it. Neutral on purpose: it
 * states what happened and does not shout.
 */
function SanctionCard({ sanction, onOpenSession }: SanctionCardProps) {
  const outcome = appealOutcome(sanction);
  const workoutId = sanction.workoutId;
  return (
    <Card>
      <View className="flex-row items-center gap-3">
        <IconTile name={ICON[sanction.kind]} />
        <View className="min-w-0 flex-1 gap-0.5">
          <Text variant="strong">{sanctionTitle(sanction.kind, 'player')}</Text>
          <Text variant="muted">{sanctionDates(sanction)}</Text>
        </View>
        {sanction.liftedAt && (
          <Badge variant="success">
            <BadgeText>Lifted</BadgeText>
          </Badge>
        )}
      </View>

      <NoteList
        notes={[
          `The reason given: ${sanction.reason}`,
          ...(sanction.appeal ? [`You wrote: ${sanction.appeal.text}`] : []),
          ...(outcome ? [outcome] : []),
          ...(sanction.appeal?.answer ? [`The reviewer answered: ${sanction.appeal.answer}`] : []),
        ]}
      />

      {workoutId && onOpenSession && (
        <Button variant="secondary" onPress={() => onOpenSession(workoutId)}>
          <ButtonText>Open the session</ButtonText>
        </Button>
      )}

      {canAppeal(sanction) && <AppealForm sanctionId={sanction.id} />}
    </Card>
  );
}

/** The one appeal a player has against a sanction. */
function AppealForm({ sanctionId }: { sanctionId: string }) {
  const appeal = useAppeal();
  const form = useForm({
    defaultValues: { text: '' },
    onSubmit: async ({ value }) => {
      try {
        await appeal.mutateAsync({ sanctionId, text: value.text.trim() });
      } catch {
        // shown from appeal.error
      }
    },
  });
  return (
    <View className="gap-3">
      <form.Field
        name="text"
        validators={{
          onSubmit: ({ value }) =>
            value.trim().length === 0 ? 'Say why this should be lifted.' : undefined,
        }}>
        {(field) => (
          <TextField
            field={field}
            label="Appeal"
            hint="You can appeal once. A reviewer reads it and answers here."
            maxLength={1000}
            multiline
          />
        )}
      </form.Field>
      <ErrorNotice error={appeal.error} />
      <form.Subscribe selector={(state) => state.isSubmitting}>
        {(submitting) => (
          <SubmitButton
            variant="secondary"
            submitting={submitting}
            onPress={() => form.handleSubmit()}>
            Send appeal
          </SubmitButton>
        )}
      </form.Subscribe>
    </View>
  );
}

export { SanctionCard };
