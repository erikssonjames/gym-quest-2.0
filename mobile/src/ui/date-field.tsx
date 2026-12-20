import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { addMonths, dateOf, monthOf } from '@/lib/days';
import { formatFullDate } from '@/lib/format';
import { AppIcon } from '@/ui/app-icon';
import { DayGrid } from '@/ui/day-grid';
import { Text } from '@/ui/text';

const MONTHS = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
];

type DateFieldProps = {
  /** What the day is: `First day`. */
  label: string;
  /** A day as `2026-12-20`. */
  value: string;
  onChange: (day: string) => void;
  /** The last day that can be picked. */
  latest: string;
};

/**
 * A day to pick from a calendar that unfolds under the field. The month and the year are stepped
 * apart, so a day of years ago is a few presses away.
 */
function DateField({ label, value, onChange, latest }: DateFieldProps) {
  const [open, setOpen] = useState(false);
  // Which month is looked at. It starts at the day that is picked each time the field is opened.
  const [shown, setShown] = useState(value);
  const month = monthOf(shown);
  const move = (months: number) => setShown(addMonths(shown, months));
  const reaches = (months: number) => addMonths(shown, months) <= latest;
  const written = formatFullDate(dateOf(value));

  return (
    <View className="gap-2">
      <Text variant="label">{label}</Text>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={`${label}: ${written}`}
        accessibilityState={{ expanded: open }}
        aria-expanded={open}
        onPress={() => {
          setShown(value);
          setOpen(!open);
        }}
        className="h-13 flex-row items-center gap-3 rounded-md border border-input bg-card px-4 active:opacity-80">
        <Text variant="strong" className="flex-1 tabular-nums">
          {written}
        </Text>
        <AppIcon name="countDays" className="text-muted-foreground" />
      </Pressable>
      {open && (
        <View className="gap-2 rounded-md border border-border p-2">
          <View className="flex-row gap-2">
            <Step
              label="month"
              value={MONTHS[dateOf(shown).getMonth()]}
              onBack={() => move(-1)}
              onForward={() => move(1)}
              canForward={reaches(1)}
            />
            <Step
              label="year"
              value={String(dateOf(shown).getFullYear())}
              onBack={() => move(-12)}
              onForward={() => move(12)}
              canForward={reaches(12)}
            />
          </View>
          <DayGrid
            span={month}
            isOn={(day) => day === value}
            canPress={(day) => day <= latest}
            dimmed
            onPress={(day) => {
              onChange(day);
              setOpen(false);
            }}
          />
        </View>
      )}
    </View>
  );
}

function Step(props: {
  label: string;
  value: string;
  onBack: () => void;
  onForward: () => void;
  canForward: boolean;
}) {
  return (
    <View className="flex-1 flex-row items-center">
      <StepButton icon="back" label={`Previous ${props.label}`} onPress={props.onBack} enabled />
      <Text variant="strong" numberOfLines={1} className="flex-1 text-center">
        {props.value}
      </Text>
      <StepButton
        icon="open"
        label={`Next ${props.label}`}
        onPress={props.onForward}
        enabled={props.canForward}
      />
    </View>
  );
}

function StepButton(props: {
  icon: 'back' | 'open';
  label: string;
  onPress: () => void;
  enabled: boolean;
}) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={props.label}
      accessibilityState={{ disabled: !props.enabled }}
      disabled={!props.enabled}
      onPress={props.onPress}
      className={`h-11 w-9 items-center justify-center active:opacity-80 ${props.enabled ? '' : 'opacity-50'}`}>
      <AppIcon name={props.icon} size="lg" />
    </Pressable>
  );
}

export { DateField };
