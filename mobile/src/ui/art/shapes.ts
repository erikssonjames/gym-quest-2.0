/**
 * What the game's own artwork is drawn with. A drawing is a list of filled shapes in a square box,
 * worked out from a few numbers, so the app (`react-native-svg`) and `scripts/render-art.mjs` draw
 * the same thing. Nothing in this folder imports React or React Native: the script runs it in Node.
 */

/** The side of the box every emblem is drawn in. */
export const ART_BOX = 64;

/** One filled shape of a drawing. Later shapes lie on top of earlier ones. */
export type Shape = {
  /** An SVG path in the drawing's box. */
  d: string;
  /** The colour it is filled with. */
  fill: string;
};

function n(value: number): string {
  return String(Math.round(value * 100) / 100);
}

/** A closed outline through the points, in order. */
export function polygon(points: [number, number][]): string {
  return `M${points.map(([x, y]) => `${n(x)} ${n(y)}`).join('L')}Z`;
}

/**
 * The same path on the other side of the box. It only understands paths written with absolute
 * `M`, `L`, `C`, `Q` and `Z`, where every number is half of an x and y pair.
 */
export function mirror(d: string, width: number = ART_BOX): string {
  return d.replace(/(-?\d*\.?\d+)[ ,]+(-?\d*\.?\d+)/g, (_, x, y) => `${n(width - Number(x))} ${y}`);
}

/** A disc. */
export function disc(cx: number, cy: number, r: number): string {
  return `M${n(cx - r)} ${n(cy)}a${n(r)} ${n(r)} 0 1 0 ${n(2 * r)} 0a${n(r)} ${n(r)} 0 1 0 ${n(-2 * r)} 0Z`;
}

// The four-point star of the reward layer, as `brand-mark.tsx` draws it in a 16-unit box: four
// curves from tip to tip.
const SPARKLE: [number, number][][] = [
  [[8.6, 5], [11, 7.4], [16, 8]],
  [[11, 8.6], [8.6, 11], [8, 16]],
  [[7.4, 11], [5, 8.6], [0, 8]],
  [[5, 7.4], [7.4, 5], [8, 0]],
];

/** The four-point star, `size` across, centred on a point. */
export function sparkle(cx: number, cy: number, size: number): string {
  const scale = size / 16;
  const at = ([x, y]: [number, number]) => `${n(cx + (x - 8) * scale)} ${n(cy + (y - 8) * scale)}`;
  return `M${at([8, 0])}${SPARKLE.map((curve) => `C${curve.map(at).join(' ')}`).join('')}Z`;
}

/** A star of rays around a point: `points` tips at `outer`, the notches between them at `inner`. */
export function burst(cx: number, cy: number, outer: number, inner: number, points: number): string {
  const corners: [number, number][] = [];
  for (let i = 0; i < points * 2; i++) {
    const radius = i % 2 === 0 ? outer : inner;
    const angle = (Math.PI * i) / points - Math.PI / 2;
    corners.push([cx + radius * Math.cos(angle), cy + radius * Math.sin(angle)]);
  }
  return polygon(corners);
}

/**
 * A ring cut into `parts` equal arcs with a gap between them, the first starting at the top and
 * the rest following clockwise. Each arc is a path to stroke, not to fill.
 */
export function ringArcs(cx: number, cy: number, r: number, parts: number, gapDegrees: number): string[] {
  const arcs: string[] = [];
  const sweep = 360 / parts;
  for (let i = 0; i < parts; i++) {
    const from = i * sweep + gapDegrees / 2 - 90;
    const to = (i + 1) * sweep - gapDegrees / 2 - 90;
    const point = (degrees: number) => {
      const angle = (degrees * Math.PI) / 180;
      return `${n(cx + r * Math.cos(angle))} ${n(cy + r * Math.sin(angle))}`;
    };
    arcs.push(`M${point(from)}A${n(r)} ${n(r)} 0 ${to - from > 180 ? 1 : 0} 1 ${point(to)}`);
  }
  return arcs;
}
