import { Pressable, View } from 'react-native';

import { Text } from '@/ui/text';

type SegmentedProps<T extends string> = {
  /** What is being chosen, for a screen reader: `Division`. */
  label: string;
  /** Two or three choices. More than that is a list to pick from. */
  options: { value: T; label: string }[];
  value: T;
  onChange: (value: T) => void;
  isDisabled?: boolean;
};

/**
 * One choice out of two or three, all of them visible: the options side by side on a track, the
 * chosen one raised to the colour of a card. It fills the width it is given. For a choice that
 * takes effect at once, not for a form field.
 */
function Segmented<T extends string>({
  label,
  options,
  value,
  onChange,
  isDisabled = false,
}: SegmentedProps<T>) {
  return (
    <View
      accessibilityRole="radiogroup"
      accessibilityLabel={label}
      className={`flex-row gap-1 rounded-md bg-secondary p-1 ${isDisabled ? 'opacity-50' : ''}`}>
      {options.map((option) => {
        const chosen = option.value === value;
        return (
          <Pressable
            key={option.value}
            accessibilityRole="radio"
            accessibilityState={{ checked: chosen, disabled: isDisabled }}
            disabled={isDisabled}
            onPress={() => {
              if (!chosen) {
                onChange(option.value);
              }
            }}
            className={`h-10 flex-1 items-center justify-center rounded-sm active:opacity-80 ${chosen ? 'bg-card' : ''}`}>
            <Text variant="strong" className={chosen ? undefined : 'text-muted-foreground'}>
              {option.label}
            </Text>
          </Pressable>
        );
      })}
    </View>
  );
}

export { Segmented };
