import { useState } from 'react';
import { Pressable, View } from 'react-native';
import Svg, { Rect } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

import { nearestIndex } from '@/lib/chart';
import { addDays, dateOf, weeksOf, type Span } from '@/lib/days';
import { formatDate, formatFullDate } from '@/lib/format';
import { DayGrid } from '@/ui/day-grid';
import { Text } from '@/ui/text';

type TrainingCalendarProps = {
  span: Span;
  /** The days somebody trained, the earliest first. */
  trained: string[];
  /** The day that is marked. The caller writes out what was done on it. */
  selected?: string;
  onSelect: (day: string) => void;
  /** The whole calendar in a sentence, for a screen reader. */
  label: string;
};

/** Up to this many weeks every day has room for its number. */
const READABLE_WEEKS = 6;
/** A year and the week it ends in. With more the days would be too small to see. */
const MOST_WEEKS = 53;
const LARGEST_DAY = 16;

/**
 * The days somebody trained. A few weeks are a calendar to read; more are a strip with a column for
 * each week, where touching it picks the training day that is nearest. A day says only whether there
 * was training: more on one day is not darker.
 */
function TrainingCalendar({ span, trained, selected, onSelect, label }: TrainingCalendarProps) {
  const weeks = weeksOf(span);
  if (weeks.length <= READABLE_WEEKS) {
    return (
      <DayGrid
        span={span}
        isOn={(day) => trained.includes(day)}
        ringed={selected}
        canPress={(day) => trained.includes(day)}
        onPress={onSelect}
        describe={(day) => (trained.includes(day) ? 'trained' : 'not trained')}
      />
    );
  }
  return (
    <Strip
      span={span}
      weeks={weeks.slice(-MOST_WEEKS)}
      cut={weeks.length > MOST_WEEKS}
      trained={trained}
      selected={selected}
      onSelect={onSelect}
      label={label}
    />
  );
}

function Strip({
  span,
  weeks,
  cut,
  trained,
  selected,
  onSelect,
  label,
}: TrainingCalendarProps & { weeks: string[][]; cut: boolean }) {
  const [width, setWidth] = useState(0);
  const [on, off, ring] = useCSSVariable([
    '--color-primary',
    '--color-secondary',
    '--color-foreground',
  ]).map((color) => (typeof color === 'string' ? color : undefined));
  const first = weeks[0][0];
  const step = Math.min(LARGEST_DAY + 2, width / weeks.length);
  const size = Math.max(1, step - (step > 8 ? 2 : 1));
  const height = step * 7;

  const pick = (x: number, y: number) => {
    const days = trained.filter((day) => day >= first);
    const distances = days.map((day) => {
      const [column, row] = placeOf(day, weeks);
      return Math.hypot((column + 0.5) * step - x, (row + 0.5) * step - y);
    });
    if (days.length > 0) {
      onSelect(days[nearestIndex(distances, Math.min(...distances))]);
    }
  };

  return (
    <View className="gap-1">
      <Pressable
        accessibilityRole="image"
        accessibilityLabel={label}
        focusable={false}
        style={{ height: Math.max(height, 1) }}
        onLayout={(event) => setWidth(event.nativeEvent.layout.width)}
        onPress={(event) => {
          // In a browser a press is a click, and says where it was under another name.
          const at = event.nativeEvent as unknown as Record<string, number | undefined>;
          pick(at.locationX ?? at.offsetX ?? 0, at.locationY ?? at.offsetY ?? 0);
        }}>
        {width > 0 && (
          <View pointerEvents="none">
            <Svg width={width} height={height}>
              {weeks.map((week, column) =>
                week.map((day, row) =>
                  day < span.from || day > span.to ? null : (
                    <Rect
                      key={day}
                      x={column * step}
                      y={row * step}
                      width={size}
                      height={size}
                      rx={Math.min(3, size / 4)}
                      fill={trained.includes(day) ? on : off}
                      stroke={day === selected ? ring : undefined}
                      strokeWidth={day === selected ? 1.5 : 0}
                    />
                  )
                )
              )}
            </Svg>
          </View>
        )}
      </Pressable>
      <View className="flex-row justify-between">
        <Text variant="muted">{endOf(first < span.from ? span.from : first, span)}</Text>
        <Text variant="muted">{endOf(span.to, span)}</Text>
      </View>
      {cut && <Text variant="muted">The last year of the days you picked.</Text>}
    </View>
  );
}

function placeOf(day: string, weeks: string[][]): [number, number] {
  const column = weeks.findIndex((week) => day >= week[0] && day < addDays(week[0], 7));
  return [column, Math.max(0, weeks[column]?.indexOf(day) ?? 0)];
}

/** An end of the strip. Both say their year when the years differ. */
function endOf(day: string, span: Span): string {
  return (span.from.slice(0, 4) === span.to.slice(0, 4) ? formatDate : formatFullDate)(dateOf(day));
}

export { TrainingCalendar };
