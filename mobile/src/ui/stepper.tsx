import { Pressable, View } from 'react-native';

import { AppIcon, type IconName } from '@/ui/app-icon';
import { Text } from '@/ui/text';

type StepperProps = {
  /** What is being set: `Sets`, `Time`. */
  label: string;
  /** What the two buttons are called for a screen reader: `Fewer sets` and `More sets`. */
  decreaseLabel: string;
  increaseLabel: string;
  /** The value as it should read, with its unit if it has one. */
  value: string;
  onDecrease: () => void;
  onIncrease: () => void;
  /** False at the lower or upper limit: that side is dimmed and does nothing. */
  canDecrease?: boolean;
  canIncrease?: boolean;
};

/**
 * A small number that is set by stepping, not typing: sets and reps in a plan. As tall as an input,
 * with a button on either side of the value.
 */
function Stepper({
  label,
  decreaseLabel,
  increaseLabel,
  value,
  onDecrease,
  onIncrease,
  canDecrease = true,
  canIncrease = true,
}: StepperProps) {
  return (
    <View className="flex-1 gap-2">
      <Text variant="label">{label}</Text>
      <View className="h-13 flex-row items-center rounded-md border border-input bg-card">
        <Step icon="decrease" label={decreaseLabel} onPress={onDecrease} enabled={canDecrease} />
        <Text variant="strong" className="flex-1 text-center tabular-nums">
          {value}
        </Text>
        <Step icon="increase" label={increaseLabel} onPress={onIncrease} enabled={canIncrease} />
      </View>
    </View>
  );
}

function Step(props: { icon: IconName; label: string; onPress: () => void; enabled: boolean }) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={props.label}
      accessibilityState={{ disabled: !props.enabled }}
      disabled={!props.enabled}
      onPress={props.onPress}
      className={`h-full w-12 items-center justify-center active:opacity-80 ${props.enabled ? '' : 'opacity-50'}`}>
      <AppIcon name={props.icon} size="lg" />
    </Pressable>
  );
}

export { Stepper };
