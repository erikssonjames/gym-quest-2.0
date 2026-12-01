import { Pressable, View } from 'react-native';

import { AppIcon } from '@/ui/app-icon';
import { Text } from '@/ui/text';

type CheckRowProps = {
  checked: boolean;
  onChange: (checked: boolean) => void;
  /** What a screen reader calls the box. */
  label: string;
  /** Said under the row, and the box is outlined, when it has to be ticked and is not. */
  error?: string;
  /** The sentence the box stands for. It can hold links. */
  children: React.ReactNode;
};

/**
 * A box to tick, with the sentence it stands for: an agreement the person gives themselves. For a
 * choice between two states that takes effect at once, use `Segmented`.
 */
function CheckRow({ checked, onChange, label, error, children }: CheckRowProps) {
  return (
    <View className="gap-1">
      <View className="flex-row items-start gap-3">
        <Pressable
          accessibilityRole="checkbox"
          accessibilityState={{ checked }}
          aria-label={label}
          aria-checked={checked}
          hitSlop={10}
          onPress={() => onChange(!checked)}
          className={`mt-0.5 h-6 w-6 items-center justify-center rounded-sm border ${
            checked ? 'border-primary bg-primary' : error ? 'border-destructive bg-card' : 'border-input bg-card'
          }`}>
          {checked && <AppIcon name="check" className="h-4 w-4 text-primary-foreground" />}
        </Pressable>
        <View className="flex-1">{children}</View>
      </View>
      {error && (
        <Text variant="muted" className="pl-9 text-destructive">
          {error}
        </Text>
      )}
    </View>
  );
}

export { CheckRow };
