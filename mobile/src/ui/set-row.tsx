import { View } from 'react-native';

import { Text } from '@/ui/text';

type SetRowProps = {
  /** Which set of its exercise this is, counting from 1. */
  number: number;
  /** What was done, already in words: `60 kg × 10`. */
  text: string;
  /** One thing at the right end: the button that removes the set while logging. */
  trailing?: React.ReactNode;
};

/** One logged set as a line under its exercise: its number on a disc, then what was done. */
function SetRow({ number, text, trailing }: SetRowProps) {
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
      {trailing}
    </View>
  );
}

export { SetRow };
