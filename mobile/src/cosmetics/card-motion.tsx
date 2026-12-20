import { useId } from 'react';
import { StyleSheet } from 'react-native';
import Animated, { interpolate, useAnimatedStyle, type SharedValue } from 'react-native-reanimated';
import Svg, {
  Circle,
  Defs,
  Ellipse,
  LinearGradient,
  Path,
  RadialGradient,
  Stop,
} from 'react-native-svg';

import { useCosmeticMotion, useSceneClock } from './motion';

// Coordinates match the 2:1 landscape. Slice from the centre just like the underlying Image.
const lights = {
  obsidian: { color: '#ffac28', x: 307, y: 33, radius: 48 },
  supernova: { color: '#ff7bde', x: 345, y: 67, radius: 95 },
  molten: { color: '#ff4b08', x: 335, y: 34, radius: 60 },
  aurora: { color: '#41ffd4', x: 131, y: 39, radius: 90 },
  holographic: { color: '#efacff', x: 351, y: 74, radius: 72 },
  cyberpunk: { color: '#ff29ab', x: 48, y: 36, radius: 63 },
  frozen: { color: '#a5faff', x: 86, y: 51, radius: 65 },
  ancient: { color: '#ffdf6e', x: 282, y: 53, radius: 77 },
};

type Scene = keyof typeof lights;
const canvas = {
  width: '100%',
  height: '100%',
  viewBox: '0 0 400 200',
  preserveAspectRatio: 'xMidYMid slice',
} as const;

export function CardMotion({ scene }: { scene: string }) {
  const enabled = useCosmeticMotion();
  if (!enabled || !Object.prototype.hasOwnProperty.call(lights, scene)) return null;
  return <Landscape scene={scene as Scene} />;
}

function Landscape({ scene }: { scene: Scene }) {
  const clock = useSceneClock();
  const id = 'scene' + useId().replace(/[^a-zA-Z0-9]/g, '');
  const { color, x, y, radius } = lights[scene];
  const pulse = useAnimatedStyle(() => {
    const t = clock.get() * Math.PI * 2;
    const flicker = scene === 'molten' || scene === 'cyberpunk' ? 0.1 * Math.sin(t * 17) : 0;
    return { opacity: 0.47 + 0.26 * Math.sin(t * 3) + flicker };
  });
  const drift = useAnimatedStyle(() => {
    const t = clock.get();
    const wave = Math.sin(t * Math.PI * 2);
    if (scene === 'aurora')
      return {
        opacity: 0.48 + 0.16 * wave,
        transform: [{ translateX: wave * 16 }, { translateY: Math.sin(t * 4 * Math.PI) * 5 }],
      };
    if (scene === 'holographic' || scene === 'frozen')
      return {
        opacity: interpolate(t, [0, 0.12, 0.46, 0.6, 1], [0, 0.65, 0.65, 0, 0]),
        transform: [{ translateX: `${interpolate(t, [0, 0.6], [-75, 75], 'clamp')}%` }],
      };
    if (scene === 'supernova')
      return {
        opacity: interpolate(t, [0, 0.17, 0.2, 0.31, 1], [0, 0, 1, 0, 0]),
        transform: [
          { translateX: `${interpolate(t, [0.17, 0.31], [52, -48], 'clamp')}%` },
          { translateY: interpolate(t, [0.17, 0.31], [-38, 48], 'clamp') },
        ],
      };
    if (scene === 'ancient') return { opacity: 0.34 + 0.2 * wave, transform: [{ translateX: wave * 7 }] };
    const flow = (t * (scene === 'cyberpunk' ? 6 : 4)) % 1;
    return { opacity: Math.sin(flow * Math.PI) * 0.78, transform: [{ translateY: flow * 18 }] };
  });

  return (
    <>
      <Animated.View pointerEvents="none" style={[StyleSheet.absoluteFill, pulse]}>
        <Svg {...canvas}>
          <Defs>
            <RadialGradient id={id} cx="50%" cy="50%" r="50%">
              <Stop offset="0" stopColor="#fff8d8" />
              <Stop offset="0.35" stopColor={color} stopOpacity={0.75} />
              <Stop offset="1" stopColor={color} stopOpacity={0} />
            </RadialGradient>
          </Defs>
          <Circle cx={x} cy={y} r={radius} fill={`url(#${id})`} />
          {scene === 'obsidian' && (
            <Circle cx={x} cy={y} r={26} fill="#090508" stroke="#ffe59a" strokeWidth={2} />
          )}
          {scene === 'supernova' && (
            <Path d="M265 67L342 64L346 20L349 64L399 67L349 70L345 116L342 70Z" fill="#fff5ed" />
          )}
          {scene === 'molten' && (
            <Path
              d="M0 20L23 24L27 65L56 80L64 130 M30 30L48 39L52 76 M376 58L360 65L354 94L329 100"
              stroke="#ffca42"
              strokeWidth={3}
              fill="none"
            />
          )}
          {scene === 'cyberpunk' && (
            <Path
              d="M43 7V45M55 0V47M89 33V86M304 25V84M329 59V104M379 30V74"
              stroke="#ff9cfc"
              strokeWidth={2}
            />
          )}
        </Svg>
      </Animated.View>
      <Animated.View pointerEvents="none" style={[StyleSheet.absoluteFill, drift]}>
        <Svg {...canvas}>
          <Defs>
            <LinearGradient id={id + 'beam'} x1="0%" y1="0%" x2="100%" y2="0%">
              <Stop offset="0" stopColor={color} stopOpacity={0} />
              <Stop
                offset="0.35"
                stopColor={scene === 'holographic' ? '#ff8eea' : color}
                stopOpacity={0.46}
              />
              <Stop offset="0.53" stopColor="white" stopOpacity={0.84} />
              <Stop
                offset="0.65"
                stopColor={scene === 'holographic' ? '#65ffff' : color}
                stopOpacity={0.52}
              />
              <Stop offset="1" stopColor={color} stopOpacity={0} />
            </LinearGradient>
          </Defs>
          {scene === 'aurora' && (
            <>
              <Path
                d="M-25 8Q134 95 212 54T430 0"
                fill="none"
                stroke="#61ffce"
                strokeWidth={16}
                opacity={0.24}
              />
              {Array.from({ length: 76 }, (_, i) => {
                const x = i * 6 - 26;
                const y = 42 + 29 * Math.sin((x - 46) / 62) + 7 * Math.cos(x / 27);
                return (
                  <Path
                    key={i}
                    d={`M${x} ${y}l-1 -${24 + 18 * Math.sin(i * 1.7)}l5 22Z`}
                    fill={i % 3 ? '#3bffc1' : '#adfaff'}
                    opacity={0.55}
                  />
                );
              })}
            </>
          )}
          {(scene === 'frozen' || scene === 'holographic') && (
            <Path d="M200 0H292L191 200H108Z" fill={`url(#${id}beam)`} />
          )}
          {scene === 'ancient' && (
            <Path d="M295 6L153 148L246 125L310 6Z M322 6L269 132L302 126Z" fill={`url(#${id}beam)`} />
          )}
          {scene === 'supernova' && <Path d="M130 79L267 51L132 82Z" fill="#fff" />}
          {scene === 'obsidian' && (
            <Path d="M374 65V79M366 68V88M356 93V119M294 119V133" stroke="#fff4af" strokeWidth={2} />
          )}
          {scene === 'molten' && (
            <Path
              d="M24 25L27 56M44 41L49 73M58 62L59 82M131 85L133 108M363 64L360 82M317 104L315 133"
              stroke="#ffed72"
              strokeWidth={2.5}
            />
          )}
          {scene === 'cyberpunk' && (
            <Path d="M36 8H53M303 23H337M321 76H348M89 47H117" stroke="#6bffff" strokeWidth={2} />
          )}
        </Svg>
      </Animated.View>
      {[0, 1, 2].map((group) => (
        <Weather scene={scene} clock={clock} group={group} key={group} />
      ))}
    </>
  );
}

// A handful of animated layers instead of a separate animation per spark or raindrop.
function Weather({ scene, clock, group }: { scene: Scene; clock: SharedValue<number>; group: number }) {
  const rain = scene === 'cyberpunk';
  const snow = scene === 'frozen';
  const fire = scene === 'molten' || scene === 'obsidian';
  const motion = useAnimatedStyle(() => {
    const speed = (rain ? 11 : fire ? 4 : 2) + group;
    const t = (clock.get() * speed + group / 3) % 1;
    const dy = rain ? 95 : snow ? 62 : fire ? -54 : scene === 'ancient' ? -16 : 0;
    const dx = rain ? -14 : Math.sin(t * 6.28 + group) * (snow ? 10 : fire ? 6 : 3);
    return {
      opacity: Math.sin(t * Math.PI) * (rain ? 0.48 : 0.92),
      transform: [{ translateX: dx }, { translateY: dy * t }],
    };
  });
  return (
    <Animated.View pointerEvents="none" style={[StyleSheet.absoluteFill, motion]}>
      <Svg {...canvas}>
        {Array.from({ length: rain ? 32 : 12 }, (_, i) => {
          const x = (i * 83 + group * 139) % 400;
          const y = ((i * 53 + group * 29) % 125) + (fire ? 36 : rain ? -70 : snow ? -32 : 0);
          const r = 0.8 + (i % 3) * 0.45;
          if (rain) return <Path key={i} d={`M${x} ${y}l-2 14`} stroke="#c1dfff" strokeWidth={0.9} />;
          if (fire) return <Ellipse key={i} cx={x} cy={y} rx={r * 0.7} ry={r * 1.6} fill="#ffd675" />;
          if (snow || scene === 'ancient')
            return <Circle key={i} cx={x} cy={y} r={r} fill={snow ? '#fff' : '#fff79a'} />;
          return <Path key={i} d={`M${x - 4} ${y}l3 -1 1 -4 1 4 3 1 -3 1 -1 4 -1 -4Z`} fill="#fff" />;
        })}
      </Svg>
    </Animated.View>
  );
}
