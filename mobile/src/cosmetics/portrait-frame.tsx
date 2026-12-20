import { useId } from 'react';
import { StyleSheet } from 'react-native';
import Svg, { Circle, Defs, LinearGradient, Path, Stop } from 'react-native-svg';

/** A polished metal bezel with the portrait's own enamel. Keep the centre and rank clear. */
export function PortraitFrame({ size, color }: { size: number; color: string }) {
  const metal = 'metal' + useId().replace(/[^a-zA-Z0-9]/g, '');
  const small = size < 48;
  return (
    <Svg
      pointerEvents="none"
      style={StyleSheet.absoluteFill}
      width={size}
      height={size}
      viewBox="0 0 100 100">
      <Defs>
        <LinearGradient id={metal} x1="10%" y1="0%" x2="95%" y2="100%">
          {['#fffbe8', '#e3ac50', '#fff8c6', '#92521c', '#ffe290', '#fffcde', '#bc792b'].map((c, i) => (
            <Stop key={i} offset={i / 6} stopColor={c} />
          ))}
        </LinearGradient>
      </Defs>
      <Circle cx={50} cy={50} r={46} fill="none" stroke="#180e0d" strokeWidth={8} />
      <Circle cx={50} cy={50} r={46} fill="none" stroke={`url(#${metal})`} strokeWidth={6.6} />
      {!small && (
        <>
          <Circle cx={50} cy={50} r={46} fill="none" stroke="#331f14" strokeWidth={3.6} />
          <Circle cx={50} cy={50} r={46} fill="none" stroke={color} strokeWidth={2.2} />
          {[0, 90, 180, 270].map((angle) => (
            <Path
              key={angle}
              transform={`rotate(${angle} 50 50)`}
              d="M42 4L50 0L58 4L50 10Z"
              fill={color}
              stroke={`url(#${metal})`}
              strokeWidth={2}
            />
          ))}
        </>
      )}
    </Svg>
  );
}
