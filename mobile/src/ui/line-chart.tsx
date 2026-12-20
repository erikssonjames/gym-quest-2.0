import { useState } from 'react';
import { View, type GestureResponderEvent } from 'react-native';
import Svg, { Circle, Line, Path } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

import { axisTicks, fractionOf, nearestIndex, type AxisUnit } from '@/lib/chart';
import { Text } from '@/ui/text';

type LineChartProps = {
  /** The earliest first, at least two. `at` is in milliseconds. */
  points: { at: number; value: number }[];
  unit: AxisUnit;
  /** How a number at the side of the chart is written. Short: it has 56px. */
  formatTick: (value: number) => string;
  /** What stands under the two ends. */
  from: string;
  to: string;
  /** The point that is marked. The caller writes out what it is, above the chart. */
  selected: number;
  onSelect: (index: number) => void;
  /** The whole chart in a sentence, for a screen reader. Its numbers belong in a list as well. */
  label: string;
};

const HEIGHT = 140;
/** Room for a dot at the edge, with the ring around it. */
const INSET = 7;
const DOT = 4;
/** With more points than this the dots would run into each other, and the line is enough. */
const DOTS_UP_TO = 14;

/**
 * One measure over time as a line. The points stand where their day is, so a break in training shows
 * as a gap. Touching the chart, or moving a pointer over it, picks the nearest point. One line and
 * one axis only: two measures are two charts.
 */
function LineChart({
  points,
  unit,
  formatTick,
  from,
  to,
  selected,
  onSelect,
  label,
}: LineChartProps) {
  const [width, setWidth] = useState(0);
  const [line, grid, surface, ink] = useCSSVariable([
    '--color-primary',
    '--color-border',
    '--color-card',
    '--color-muted-foreground',
  ]).map((color) => (typeof color === 'string' ? color : undefined));

  const ticks = axisTicks(
    points.map((point) => point.value),
    unit
  );
  const start = points[0].at;
  const end = points[points.length - 1].at;
  const right = Math.max(INSET, width - INSET);
  const across = points.map((point) => INSET + fractionOf(point.at, start, end) * (right - INSET));
  const down = (value: number) =>
    HEIGHT - INSET - fractionOf(value, ticks[0], ticks[ticks.length - 1]) * (HEIGHT - 2 * INSET);
  const path = points
    .map((point, index) => `${index === 0 ? 'M' : 'L'}${across[index]} ${down(point.value)}`)
    .join(' ');
  const dots = points.length <= DOTS_UP_TO ? points.map((_, index) => index) : [];

  const pick = (x: number) => {
    const index = nearestIndex(across, x);
    if (index !== selected) {
      onSelect(index);
    }
  };
  const touch = (event: GestureResponderEvent) => pick(event.nativeEvent.locationX);

  return (
    <View accessible accessibilityRole="image" accessibilityLabel={label} className="gap-1">
      <View className="flex-row gap-2">
        {/* What is inside takes no touches, so a touch is measured from the edge of the chart. A
            screen that starts to scroll takes the touch over. */}
        <View
          className="flex-1"
          style={{ height: HEIGHT }}
          onLayout={(event) => setWidth(event.nativeEvent.layout.width)}
          onStartShouldSetResponder={() => true}
          onMoveShouldSetResponder={() => true}
          onResponderGrant={touch}
          onResponderMove={touch}
          onPointerMove={(event) => pick(event.nativeEvent.offsetX)}>
          {width > 0 && (
            <View pointerEvents="none">
              <Svg width={width} height={HEIGHT}>
                {ticks.map((tick) => (
                  <Line
                    key={tick}
                    x1={0}
                    x2={width}
                    y1={down(tick)}
                    y2={down(tick)}
                    stroke={grid}
                    strokeWidth={1}
                  />
                ))}
                <Line
                  x1={across[selected]}
                  x2={across[selected]}
                  y1={0}
                  y2={HEIGHT}
                  stroke={ink}
                  strokeWidth={1}
                />
                <Path
                  d={path}
                  fill="none"
                  stroke={line}
                  strokeWidth={2}
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
                {[...dots.filter((index) => index !== selected), selected].map((index) => (
                  <Circle
                    key={index}
                    cx={across[index]}
                    cy={down(points[index].value)}
                    r={index === selected ? DOT + 1 : DOT}
                    fill={line}
                    stroke={surface}
                    strokeWidth={2}
                  />
                ))}
              </Svg>
            </View>
          )}
        </View>
        <View className="w-14" style={{ height: HEIGHT }}>
          {ticks.map((tick) => (
            <Text
              key={tick}
              variant="muted"
              numberOfLines={1}
              className="absolute left-0 tabular-nums"
              style={{ top: Math.min(HEIGHT - 18, Math.max(0, down(tick) - 9)) }}>
              {formatTick(tick)}
            </Text>
          ))}
        </View>
      </View>
      <View className="mr-16 flex-row justify-between">
        <Text variant="muted">{from}</Text>
        <Text variant="muted">{to}</Text>
      </View>
    </View>
  );
}

export { LineChart };
