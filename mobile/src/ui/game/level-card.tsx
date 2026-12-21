import { Image } from 'expo-image';
import { CardMotion } from '@/cosmetics/card-motion';
import { styleFor } from '@/cosmetics/styles';
import { useEffect, useId } from 'react';
import { View } from 'react-native';
import Animated, {
  cancelAnimation,
  Easing,
  useAnimatedStyle,
  useReducedMotion,
  useSharedValue,
  withDelay,
  withRepeat,
  withSequence,
  withTiming,
} from 'react-native-reanimated';
import Svg, { Defs, LinearGradient, Path, Rect, Stop } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

import { formatCount, formatNumber, formatXp } from '@/lib/format';
import {
  CARD_BOX,
  FIRST_STAR,
  rankCard,
  STAR_EVERY,
  STARS,
  starsAt,
  type RankCard,
} from '@/ui/art/rank-cards';
import { SPARKLE_PATH } from '@/ui/brand-mark';
import { Card } from '@/ui/card';
import { ProgressBar } from '@/ui/progress-bar';
import { Text } from '@/ui/text';

import { RankEmblem } from './rank-emblem';

/** A rank as the backend names it, with the level it begins at. */
type Rank = { id: string; name: string; level: number };

type LevelCardProps = {
  level: number;
  /** The rank the level is in. It decides what the card is made of. */
  rank: Rank;
  /** The rank after it. Left out at the last one. */
  nextRank?: Rank;
  /** Everything the player has earned. */
  totalXp: number;
  /** XP earned since reaching `level`. */
  xpIntoLevel: number;
  /** XP between `level` and the next one. */
  xpForLevel: number;
  /** Sweeps a shine across the bar: a payout just moved it. */
  shine?: boolean;
  cardStyle?: string;
  identity?: React.ReactNode;
  still?: boolean;
};

/**
 * The hero of the Train screen and of a player's profile: the player's rank and level, how far it is to the
 * next of both, and the XP bar. On Train it comes first, directly under the top bar; on a profile it
 * opens `Progress`. One per screen.
 * The streak is not in it: that lives in the header as a `StreakChip`.
 *
 * The card grows with the player. A new player has a plain one; from the second rank on it is made
 * of the material the rank is named after, with more on it the higher the rank, and beyond the
 * last rank it gains a star every 25 levels (`art/rank-cards.ts`).
 */
function LevelCard({
  level,
  rank,
  nextRank,
  totalXp,
  xpIntoLevel,
  xpForLevel,
  shine = false,
  cardStyle,
  identity,
  still = false,
}: LevelCardProps) {
  const look = styleFor(cardStyle).look ?? rankCard(rank.id, level);
  const remaining = Math.max(0, xpForLevel - xpIntoLevel);
  const main = look && { color: look.text };
  const quiet = look && { color: look.quiet };

  return (
    <Card
      className={look ? 'overflow-hidden border-0' : 'overflow-hidden border-xp'}
      style={
        look && {
          padding: 18,
          paddingBottom: look.scene ? 30 : 18,
          paddingTop: look.scene ? (identity ? 110 : 86) : 18,
        }
      }>
      {look ? (
        <RankSurface look={still ? { ...look, sheen: false } : look} banner={identity ? 172 : 135} />
      ) : (
        <PlainGradient />
      )}
      {identity}
      <View className="flex-row items-center gap-3">
        <RankEmblem rank={rank.id} size={look ? 68 : 56} />
        <View className="min-w-0 flex-1">
          <Text variant="label" style={quiet} numberOfLines={1}>
            {rank.name}
          </Text>
          <Text
            variant="title"
            className="text-[28px] leading-[34px]"
            style={[main, look?.scene ? { fontWeight: '900', letterSpacing: -1 } : undefined]}>
            Level {formatNumber(level)}
          </Text>
        </View>
        <View className="items-end gap-0.5">
          <Text variant="heading" className="tabular-nums" style={main}>
            {formatNumber(totalXp)}
          </Text>
          <Text variant="label" style={quiet}>
            Total XP
          </Text>
        </View>
      </View>

      <View className="gap-1.5">
        <ProgressBar
          value={xpForLevel > 0 ? xpIntoLevel / xpForLevel : 0}
          tone="xp"
          size="lg"
          shine={shine}
          colours={look && { fill: look.bar, track: look.track }}
          label={`Progress to level ${formatNumber(level + 1)}`}
        />
        <View className="flex-row justify-between gap-2">
          {/* What is left, not what is done. */}
          <Text variant="muted" style={quiet}>
            {formatXp(remaining)} to level {formatNumber(level + 1)}
          </Text>
          <Text variant="muted" className="tabular-nums" style={quiet}>
            {formatNumber(xpIntoLevel)} / {formatNumber(xpForLevel)}
          </Text>
        </View>
      </View>

      {nextRank ? (
        <StepsToRank level={level} rank={rank} nextRank={nextRank} look={look} />
      ) : (
        <StarsBeyond level={level} look={look} />
      )}
    </Card>
  );
}

/** A line of marks, one per level on the way to the next rank, and how many levels are left. */
function StepsToRank({
  level,
  rank,
  nextRank,
  look,
}: {
  level: number;
  rank: Rank;
  nextRank: Rank;
  look: RankCard | undefined;
}) {
  const steps = Math.max(1, nextRank.level - rank.level);
  const left = Math.max(0, nextRank.level - level);
  return (
    <View className="flex-row items-center gap-3">
      <View
        accessibilityElementsHidden
        importantForAccessibility="no-hide-descendants"
        className="flex-1 flex-row gap-1">
        {Array.from({ length: steps }, (_, index) => {
          const reached = index < level - rank.level;
          return (
            <View
              key={index}
              className={`h-1 flex-1 rounded-full ${look ? '' : reached ? 'bg-xp' : 'bg-secondary'}`}
              style={look && { backgroundColor: reached ? look.bar : look.track }}
            />
          );
        })}
      </View>
      <Text variant="muted" className="font-semibold" style={look && { color: look.text }}>
        {formatCount(left, 'level')} to {nextRank.name}
      </Text>
    </View>
  );
}

/** Past the last rank: the stars earned so far, and the level of the next one. */
function StarsBeyond({ level, look }: { level: number; look: RankCard | undefined }) {
  const earned = starsAt(level);
  const next = earned === 0 ? FIRST_STAR : FIRST_STAR + earned * STAR_EVERY;
  return (
    <View className="flex-row items-center justify-between gap-3">
      <View
        accessible
        accessibilityLabel={`${formatCount(earned, 'star')} of ${STARS}`}
        className="flex-row gap-1">
        {Array.from({ length: STARS }, (_, index) => (
          <Svg key={index} width={20} height={20} viewBox="0 0 16 16">
            <Path
              d={SPARKLE_PATH}
              fill={index < earned ? look?.edge[0] : look?.quiet}
              opacity={index < earned ? 1 : 0.28}
            />
          </Svg>
        ))}
      </View>
      <Text variant="muted" className="font-semibold" style={look && { color: look.text }}>
        {earned === STARS ? 'Every star there is' : `Next star at level ${formatNumber(next)}`}
      </Text>
    </View>
  );
}

function useSvgId(name: string): string {
  return `${name}-${useId().replace(/[^a-zA-Z0-9]/g, '')}`;
}

/**
 * What the card of a rank is made of, behind its content: the surface, the pattern and the edge.
 * Place it first in something with `rounded-lg overflow-hidden`.
 */
function RankSurface({ look, banner }: { look: RankCard; banner?: number }) {
  const surface = useSvgId('surface');
  const edge = useSvgId('edge');
  const last = look.surface.length - 1;
  return (
    <View className="pointer-events-none absolute inset-0">
      <Svg width="100%" height="100%" style={{ position: 'absolute' }}>
        <Defs>
          <LinearGradient id={surface} x1="0" y1="0" x2="1" y2="1">
            {look.surface.map((colour, index) => (
              <Stop key={index} offset={index / last} stopColor={colour} />
            ))}
          </LinearGradient>
        </Defs>
        <Rect width="100%" height="100%" fill={look.scene ? '#030815' : `url(#${surface})`} />
      </Svg>
      {look.scene ? (
        <>
          <View
            style={{
              position: 'absolute',
              width: '100%',
              height: banner ?? '100%',
              overflow: 'hidden',
              backgroundColor: '#030815',
            }}>
            <Image
              source={look.scene.source}
              contentFit="cover"
              cachePolicy="memory-disk"
              style={{ position: 'absolute', width: '100%', height: '100%' }}
            />
            {look.sheen && <CardMotion key={look.scene.id} scene={look.scene.id} />}
            <Svg width="100%" height="100%" style={{ position: 'absolute' }}>
              <Defs>
                <LinearGradient id={surface + 'shade'} x1="0%" x2="0%" y1="0%" y2="100%">
                  <Stop offset="0" stopColor="#030815" stopOpacity={0.04} />
                  <Stop offset="0.43" stopColor="#030815" stopOpacity={0.09} />
                  <Stop offset="0.74" stopColor="#030815" stopOpacity={0.78} />
                  <Stop offset="1" stopColor="#030815" stopOpacity={1} />
                </LinearGradient>
              </Defs>
              <Rect width="100%" height="100%" fill={`url(#${surface}shade)`} />
            </Svg>
          </View>
        </>
      ) : (
        <Svg
          width="100%"
          height="100%"
          style={{ position: 'absolute' }}
          viewBox={`0 0 ${CARD_BOX.width} ${CARD_BOX.height}`}
          preserveAspectRatio="xMaxYMid slice">
          {look.pattern.map((shape, index) => (
            <Path key={index} d={shape.d} fill={shape.fill} opacity={shape.opacity} />
          ))}
        </Svg>
      )}
      {!look.scene && look.sheen && <Sheen />}
      {look.scene && (
        <Svg
          width="100%"
          height="100%"
          viewBox="0 0 360 160"
          preserveAspectRatio="none"
          style={{ position: 'absolute' }}>
          <Path
            d="M10 28V12L16 6H68L76 9H104 M350 28V12L344 6H292L284 9H256 M10 132V148L16 154H68L76 151H104 M350 132V148L344 154H292L284 151H256"
            fill="none"
            stroke={look.bar}
            strokeWidth={1}
          />
          <Path d="M169 3L180 6L191 3L180 11Z M169 157L180 154L191 157L180 149Z" fill={look.bar} />
        </Svg>
      )}
      <Svg width="100%" height="100%" style={{ position: 'absolute' }}>
        <Defs>
          <LinearGradient id={edge} x1="0" y1="0" x2="0" y2="1">
            {(look.scene ? [look.edge[0], '#fff8d9', look.edge[1], look.bar, '#fff5ce'] : look.edge).map(
              (colour, i, stops) => (
                <Stop key={i} offset={i / (stops.length - 1)} stopColor={colour} />
              )
            )}
          </LinearGradient>
        </Defs>
        {/* Half of the line falls outside the card, so it is drawn twice as thick. */}
        <Rect
          width="100%"
          height="100%"
          rx={CORNER}
          fill="none"
          stroke={`url(#${edge})`}
          strokeWidth={look.edgeWidth * 2}
        />
      </Svg>
    </View>
  );
}

/** The corner of a card: `rounded-lg`. */
const CORNER = 16;

/** The light takes this long to cross the card, and this long to come back. */
const SHEEN_MS = 1600;
const SHEEN_REST_MS = 5200;

/** A light that crosses the card now and then. With reduce motion on there is none. */
function Sheen() {
  const id = useSvgId('sheen');
  const reduceMotion = useReducedMotion();
  const place = useSharedValue(0);

  useEffect(() => {
    if (reduceMotion) {
      return;
    }
    place.set(
      withRepeat(
        withSequence(
          withDelay(SHEEN_REST_MS, withTiming(1, { duration: SHEEN_MS, easing: Easing.inOut(Easing.ease) })),
          withTiming(0, { duration: 0 })
        ),
        -1
      )
    );
    return () => cancelAnimation(place);
  }, [place, reduceMotion]);

  // The band is two fifths of the card wide and goes from before its start to past its end.
  const band = useAnimatedStyle(() => ({
    transform: [{ translateX: `${-140 + place.get() * 440}%` }, { skewX: '-18deg' }],
  }));
  if (reduceMotion) {
    return null;
  }
  return (
    <Animated.View style={[{ position: 'absolute', top: 0, bottom: 0, left: 0, width: '40%' }, band]}>
      <Svg width="100%" height="100%">
        <Defs>
          <LinearGradient id={id} x1="0" y1="0" x2="1" y2="0">
            <Stop offset="0" stopColor="white" stopOpacity={0} />
            <Stop offset="0.5" stopColor="white" stopOpacity={0.3} />
            <Stop offset="1" stopColor="white" stopOpacity={0} />
          </LinearGradient>
        </Defs>
        <Rect width="100%" height="100%" fill={`url(#${id})`} />
      </Svg>
    </Animated.View>
  );
}

/** The first rank: `xpSoft` fading into `surface` from the top-left corner. */
function PlainGradient() {
  const id = useSvgId('level');
  const [from, to] = useCSSVariable(['--color-xp-soft', '--color-card']);
  if (typeof from !== 'string' || typeof to !== 'string') {
    return null;
  }
  return (
    <View className="pointer-events-none absolute inset-0">
      <Svg width="100%" height="100%">
        <Defs>
          <LinearGradient id={id} x1="0" y1="0" x2="1" y2="1">
            <Stop offset="0" stopColor={from} />
            <Stop offset="0.72" stopColor={to} />
          </LinearGradient>
        </Defs>
        <Rect width="100%" height="100%" fill={`url(#${id})`} />
      </Svg>
    </View>
  );
}

export { LevelCard, PlainGradient, RankSurface };
