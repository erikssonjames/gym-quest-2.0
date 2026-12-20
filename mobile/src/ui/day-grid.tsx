import { Pressable, View } from 'react-native';

import { dateOf, weeksOf, type Span } from '@/lib/days';
import { formatFullDate, formatNumber } from '@/lib/format';
import { Text } from '@/ui/text';

const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

type DayGridProps = {
  /** The days that are shown. The rest of their first and last week stays empty. */
  span: Span;
  /** Whether a day is filled: it was trained on, or it is the one that was picked. */
  isOn: (day: string) => boolean;
  /** The day with the ring around it, next to the ones that are filled. */
  ringed?: string;
  /** Whether a day can be pressed. One that cannot is only read. */
  canPress: (day: string) => boolean;
  onPress: (day: string) => void;
  /** Days that cannot be pressed step back: a picker's, where those are out of reach. */
  dimmed?: boolean;
  /** What is said about a day after its date: `trained`. */
  describe?: (day: string) => string | undefined;
};

/** Some days as a calendar: a row for each week, from Monday, with the number of every day. */
function DayGrid({ span, isOn, ringed, canPress, onPress, dimmed = false, describe }: DayGridProps) {
  return (
    <View className="gap-1">
      <View className="flex-row gap-1" aria-hidden>
        {WEEKDAYS.map((name) => (
          <Text key={name} variant="muted" className="flex-1 text-center">
            {name}
          </Text>
        ))}
      </View>
      {weeksOf(span).map((week) => (
        <View key={week[0]} className="flex-row gap-1">
          {week.map((day) => {
            if (day < span.from || day > span.to) {
              // As wide as a day, its border included.
              return <View key={day} className="h-11 flex-1 border-2 border-transparent" />;
            }
            const on = isOn(day);
            const pressable = canPress(day);
            const said = describe?.(day);
            return (
              <Pressable
                key={day}
                accessibilityRole={pressable ? 'button' : 'text'}
                accessibilityLabel={[formatFullDate(dateOf(day)), said].filter(Boolean).join(', ')}
                accessibilityState={pressable ? { selected: ringed ? day === ringed : on } : undefined}
                disabled={!pressable}
                onPress={() => onPress(day)}
                className={`h-11 flex-1 items-center justify-center rounded-sm border-2 active:opacity-80 ${
                  on ? 'bg-primary' : pressable || !dimmed ? 'bg-secondary' : 'bg-transparent'
                } ${day === ringed ? 'border-foreground' : 'border-transparent'}`}>
                <Text
                  variant={on ? 'strong' : 'muted'}
                  className={`tabular-nums ${on ? 'text-primary-foreground' : ''}`}>
                  {formatNumber(dateOf(day).getDate())}
                </Text>
              </Pressable>
            );
          })}
        </View>
      ))}
    </View>
  );
}

export { DayGrid };
