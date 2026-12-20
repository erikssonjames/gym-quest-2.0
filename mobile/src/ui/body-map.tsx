import { useState } from 'react';
import { Pressable, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

import { formatCount } from '@/lib/format';
import { BODY, BODY_OUTLINE, muscleAt, musclesOn, strengthOf, type BodySide } from '@/ui/art/body';
import { Text } from '@/ui/text';

type BodyMapProps = {
  /** How much each muscle was trained, by its name at the backend. */
  muscles: { muscle: string; direct: number; indirect: number }[];
  /** The muscle that is marked. The caller writes out what was done for it. */
  selected?: string;
  onSelect: (muscle: string) => void;
};

/** How strong the colour is for each step of `strengthOf`, the first for no direct set at all. */
const STEPS = [0, 0.3, 0.5, 0.75, 1];

const SIDES: { side: BodySide; name: string }[] = [
  { side: 'front', name: 'Front' },
  { side: 'back', name: 'Back' },
];

/**
 * A body from the front and from behind, each muscle the stronger coloured the more direct sets it
 * had next to the others. A muscle that only worked along has an outline. Touching it picks the
 * nearest muscle. It never stands alone: the same numbers are in a list next to it, which is also
 * what a screen reader reads.
 */
function BodyMap({ muscles, selected, onSelect }: BodyMapProps) {
  const most = Math.max(0, ...muscles.map((one) => one.direct));
  return (
    <View className="gap-4">
      <View className="flex-row gap-4">
        {SIDES.map(({ side, name }) => (
          <View key={side} className="flex-1 items-center gap-2">
            <Body side={side} name={name} most={most} {...{ muscles, selected, onSelect }} />
            <Text variant="muted">{name}</Text>
          </View>
        ))}
      </View>
      <Legend most={most} />
    </View>
  );
}

function useBodyColours() {
  const [fill, none, body, gap, ring] = useCSSVariable([
    '--color-primary',
    '--color-border',
    '--color-secondary',
    '--color-card',
    '--color-foreground',
  ]).map((color) => (typeof color === 'string' ? color : undefined));
  return { fill, none, body, gap, ring };
}

function Body({
  side,
  name,
  most,
  muscles,
  selected,
  onSelect,
}: BodyMapProps & { side: BodySide; name: string; most: number }) {
  const [width, setWidth] = useState(0);
  const { fill, none, body, gap, ring } = useBodyColours();
  // The marked muscle is drawn last, so that its ring lies over the ones around it.
  const drawn = [...musclesOn(side)].sort(
    (a, b) => Number(a.muscle === selected) - Number(b.muscle === selected)
  );
  return (
    <Pressable
      accessibilityRole="image"
      accessibilityLabel={`${name} of the body. The list of muscles says the same in numbers.`}
      focusable={false}
      className="w-full max-w-[190px]"
      style={{ aspectRatio: BODY.width / BODY.height }}
      onLayout={(event) => setWidth(event.nativeEvent.layout.width)}
      onPress={(event) => {
        // In a browser a press is a click, and says where it was under another name.
        const at = event.nativeEvent as unknown as Record<string, number | undefined>;
        const scale = BODY.width / width;
        const muscle = muscleAt(
          side,
          (at.locationX ?? at.offsetX ?? 0) * scale,
          (at.locationY ?? at.offsetY ?? 0) * scale
        );
        if (muscle) {
          onSelect(muscle);
        }
      }}>
      <View pointerEvents="none" className="h-full w-full">
        <Svg width="100%" height="100%" viewBox={`0 0 ${BODY.width} ${BODY.height}`}>
          {BODY_OUTLINE.map((d) => (
            <Path key={d} d={d} fill={body} />
          ))}
          {drawn.map(({ muscle, d }) => {
            const { direct = 0, indirect = 0 } = muscles.find((one) => one.muscle === muscle) ?? {};
            const step = strengthOf(direct, most);
            const along = step === 0 && indirect > 0;
            const marked = muscle === selected;
            return [
              <Path key={muscle} d={d} fill={none} />,
              <Path
                key={`${muscle}-sets`}
                d={d}
                fill={fill}
                fillOpacity={STEPS[step]}
                stroke={marked ? ring : along ? fill : gap}
                strokeWidth={marked ? 1.4 : along ? 1 : 0.6}
                strokeLinejoin="round"
              />,
            ];
          })}
        </Svg>
      </View>
    </Pressable>
  );
}

/** What the colours stand for. The strongest is the muscle with the most direct sets. */
function Legend({ most }: { most: number }) {
  return (
    <View className="flex-row flex-wrap items-center gap-x-4 gap-y-2">
      {most > 0 && (
        <View className="flex-row items-center gap-2">
          <Text variant="muted">1</Text>
          <View className="flex-row gap-0.5">
            {STEPS.slice(1).map((step) => (
              <View key={step} className="h-3 w-5 rounded-xs bg-border">
                <View className="h-full w-full rounded-xs bg-primary" style={{ opacity: step }} />
              </View>
            ))}
          </View>
          <Text variant="muted">{formatCount(most, 'direct set')}</Text>
        </View>
      )}
      <View className="flex-row items-center gap-2">
        <View className="h-3 w-5 rounded-xs border border-primary bg-border" />
        <Text variant="muted">Indirect only</Text>
      </View>
      <View className="flex-row items-center gap-2">
        <View className="h-3 w-5 rounded-xs bg-border" />
        <Text variant="muted">{formatCount(0, 'set')}</Text>
      </View>
    </View>
  );
}

export { BodyMap };
