import { View } from 'react-native';

import { Text } from '@/ui/text';

type SetRowProps = {
  /** Which set of its exercise this is, counting from 1. */
  number: number;
  /** What was done, already in words: `60 kg × 10`. */
  text: string;
};

/** One set of a finished workout as a line under its exercise: its number on a disc, then what was done. */
function SetRow({ number, text }: SetRowProps) {
  return (
    <View accessible accessibilityLabel={`Set ${number}: ${text}`} className="min-h-10 flex-row items-center gap-3">
      <View className="h-7 w-7 items-center justify-center rounded-full bg-secondary">
        <Text variant="muted" className="font-bold tabular-nums">
          {number}
        </Text>
      </View>
      <Text variant="strong" className="flex-1 tabular-nums">
        {text}
      </Text>
    </View>
  );
}

export { SetRow };
