import { View } from 'react-native';
import Svg, { Circle } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

import { clampFraction } from '@/lib/format';
import { AppIcon, type IconName } from '@/ui/app-icon';

const TONES = {
  /** Something of the game that is still under way. */
  xp: { ring: '--color-xp', icon: 'text-xp', ground: 'bg-xp-soft' },
  /** Done. */
  success: { ring: '--color-success', icon: 'text-success', ground: 'bg-success-soft' },
} as const;

type ProgressRingProps = {
  icon: IconName;
  /** From 0 to 1. Anything outside is clamped. */
  value: number;
  tone?: keyof typeof TONES;
  /** What the ring measures, for a screen reader. The numbers belong in text next to it. */
  label?: string;
  size?: number;
};

const WIDTH = 4;

/**
 * An icon inside a ring that fills up: what is counted and how far along it is, in the place where
 * a row has its icon tile. Quests lead with it, so a list of quests never looks like a plain list.
 */
function ProgressRing({ icon, value, tone = 'xp', label, size = 44 }: ProgressRingProps) {
  const done = clampFraction(value);
  const look = TONES[tone];
  const [ring, track] = useCSSVariable([look.ring, '--color-border']);
  const radius = (size - WIDTH) / 2;
  const around = 2 * Math.PI * radius;
  return (
    <View
      accessibilityRole="progressbar"
      accessibilityLabel={label}
      accessibilityValue={{ min: 0, max: 100, now: Math.round(done * 100) }}
      className={`items-center justify-center rounded-full ${done > 0 ? look.ground : ''}`}
      style={{ width: size, height: size }}>
      <View className="absolute inset-0">
        <Svg width={size} height={size}>
          <Circle
            cx={size / 2}
            cy={size / 2}
            r={radius}
            fill="none"
            stroke={typeof track === 'string' ? track : undefined}
            strokeWidth={WIDTH}
          />
          {done > 0 && (
            <Circle
              cx={size / 2}
              cy={size / 2}
              r={radius}
              fill="none"
              stroke={typeof ring === 'string' ? ring : undefined}
              strokeWidth={WIDTH}
              strokeLinecap="round"
              strokeDasharray={`${around * done} ${around}`}
              // It starts at the top and goes clockwise.
              transform={`rotate(-90 ${size / 2} ${size / 2})`}
            />
          )}
        </Svg>
      </View>
      <AppIcon name={icon} className={`h-5 w-5 ${done > 0 ? look.icon : 'text-muted-foreground'}`} />
    </View>
  );
}

export { ProgressRing };
