import { View } from 'react-native';

import { AppIcon } from '@/ui/app-icon';
import { Text } from '@/ui/text';

type NoteListProps = {
  /** Whole sentences, in the order to read them. */
  notes: string[];
};

/**
 * A few sentences that explain something, each behind a small icon: how a session was counted, why
 * its XP is held. Quiet on purpose: a note is information, not an error, so it is never `danger`.
 * It goes inside a `Card`.
 */
function NoteList({ notes }: NoteListProps) {
  return (
    <View className="gap-3">
      {notes.map((note, index) => (
        <View key={index} className="flex-row items-start gap-2">
          <AppIcon name="note" size="sm" className="mt-px text-muted-foreground" />
          <Text variant="muted" className="flex-1">
            {note}
          </Text>
        </View>
      ))}
    </View>
  );
}

export { NoteList };
