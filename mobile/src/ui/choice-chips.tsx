import { Pressable, View } from 'react-native';

import { AppIcon } from '@/ui/app-icon';
import { Text } from '@/ui/text';

type ChoiceChipsProps<T extends string> = {
  /** What is being chosen: `Goal`. It stands above the chips. */
  label: string;
  /** Said next to the label, such as what choosing nothing means. */
  hint?: string;
  options: { value: T; label: string }[];
  chosen: T[];
  /** Called with the option that was pressed. Whether that adds, removes or replaces is the caller's. */
  onPress: (value: T) => void;
  /** Any number can be chosen, not exactly one. */
  multiple?: boolean;
};

/**
 * A few short choices as chips that wrap over as many lines as they need: one out of more than fit
 * in a `Segmented`, or any number of them. A chosen chip has a tick, so colour is not all that says it.
 */
function ChoiceChips<T extends string>({
  label,
  hint,
  options,
  chosen,
  onPress,
  multiple = false,
}: ChoiceChipsProps<T>) {
  return (
    <View className="gap-2">
      <View className="flex-row flex-wrap items-baseline gap-x-2">
        <Text variant="label">{label}</Text>
        {hint && <Text variant="muted">{hint}</Text>}
      </View>
      <View
        accessibilityRole={multiple ? undefined : 'radiogroup'}
        accessibilityLabel={label}
        className="flex-row flex-wrap gap-2">
        {options.map((option) => {
          const on = chosen.includes(option.value);
          return (
            <Pressable
              key={option.value}
              accessibilityRole={multiple ? 'checkbox' : 'radio'}
              accessibilityState={{ checked: on }}
              aria-label={option.label}
              aria-checked={on}
              onPress={() => onPress(option.value)}
              className={`h-11 flex-row items-center gap-1.5 rounded-full border px-4 active:opacity-80 ${
                on ? 'border-primary bg-primary' : 'border-input bg-card'
              }`}>
              {on && <AppIcon name="check" size="sm" className="text-primary-foreground" />}
              <Text variant="strong" className={on ? 'text-primary-foreground' : undefined}>
                {option.label}
              </Text>
            </Pressable>
          );
        })}
      </View>
    </View>
  );
}

export { ChoiceChips };
