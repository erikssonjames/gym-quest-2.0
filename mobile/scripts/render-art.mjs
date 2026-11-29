// Draws the game's own artwork outside the app: every rank emblem, badge emblem and glyph as an SVG
// file, and sheets that show the whole set on the light and the dark card. Run with `pnpm art`
// after changing anything in `src/ui/art`, and look at `art-preview/`. Nothing it writes is
// committed: the app draws the same shapes itself, from the same files.
import { Resvg } from '@resvg/resvg-js';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { registerHooks } from 'node:module';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

// The art is TypeScript that imports its neighbours without an extension, as the app's code does.
registerHooks({
  resolve(specifier, context, next) {
    try {
      return next(specifier, context);
    } catch (error) {
      if (specifier.startsWith('.')) {
        return next(`${specifier}.ts`, context);
      }
      throw error;
    }
  },
});

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const out = join(root, 'art-preview');

const { ART_BOX, ringArcs } = await import('../src/ui/art/shapes.ts');
const { RANK_IDS, rankArt } = await import('../src/ui/art/ranks.ts');
const { GLYPHS } = await import('../src/ui/art/glyphs.ts');
const { BADGE_RING, badgeColours } = await import('../src/ui/art/badges.ts');

// The design system's colours, as `src/global.css` has them.
const THEMES = {
  light: {
    card: '#ffffff',
    text: '#101418',
    muted: '#5b6573',
    secondary: '#eceef2',
    border: '#dde1e7',
    xp: '#7048e8',
    xpSoft: '#f4f0ff',
    xpForeground: '#ffffff',
  },
  dark: {
    card: '#161b21',
    text: '#f1f3f5',
    muted: '#8b96a3',
    secondary: '#1f262e',
    border: '#2a323c',
    xp: '#9775fa',
    xpSoft: '#1e1836',
    xpForeground: '#101418',
  },
};

function write(path, data) {
  const target = join(out, path);
  mkdirSync(dirname(target), { recursive: true });
  writeFileSync(target, data);
}

function png(path, svg, width) {
  write(path, new Resvg(svg, { fitTo: { mode: 'width', value: width } }).render().asPng());
  console.log(`art-preview/${path}`);
}

function attributes(attrs) {
  return Object.entries(attrs)
    .filter(([name]) => name !== 'key')
    .map(([name, value]) => `${name}="${value}"`)
    .join(' ');
}

/** The inside of an emblem's SVG. */
function shapes(list) {
  return list.map((shape) => `<path d="${shape.d}" fill="${shape.fill}"/>`).join('');
}

/** The inside of a glyph's SVG, in one colour. */
function glyph(nodes, colour) {
  const lines = nodes.map(([tag, attrs]) => `<${tag} ${attributes(attrs)}/>`).join('');
  return `<g fill="none" stroke="${colour}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${lines}</g>`;
}

/** An icon of Lucide's, read from the package without loading React. */
function lucide(name) {
  const source = readFileSync(join(root, 'node_modules/lucide-react-native/dist/esm/icons', `${name}.mjs`), 'utf8');
  const data = source.slice(source.indexOf('{', source.indexOf('__iconData')), source.indexOf('};') + 1);
  return new Function(`return ${data}`)().node;
}

/** A badge's emblem: the ring of its tiers around the glyph of what it counts. */
function badge(nodes, tier, tiers, theme) {
  const colours = badgeColours(tier, tiers);
  const pick = (role) => theme[role];
  const ring = ringArcs(ART_BOX / 2, ART_BOX / 2, BADGE_RING.radius, tiers, BADGE_RING.gap)
    .map(
      (d, index) =>
        `<path d="${d}" fill="none" stroke="${pick(index < tier ? colours.reached : colours.track)}" stroke-width="${BADGE_RING.width}" stroke-linecap="round"/>`
    )
    .join('');
  const size = BADGE_RING.glyph;
  const offset = (ART_BOX - size) / 2;
  return (
    ring +
    `<circle cx="32" cy="32" r="${BADGE_RING.disc}" fill="${pick(colours.disc)}"/>` +
    `<g transform="translate(${offset} ${offset}) scale(${size / 24})">${glyph(nodes, pick(colours.glyph))}</g>`
  );
}

function svg(content, box = ART_BOX) {
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${box} ${box}">${content}</svg>\n`;
}

/** Places a drawing of `box` units at (x, y), `size` wide. */
function place(content, x, y, size, box = ART_BOX) {
  return `<g transform="translate(${x} ${y}) scale(${size / box})">${content}</g>`;
}

function label(text, x, y, colour) {
  return `<text x="${x}" y="${y}" font-family="sans-serif" font-size="11" fill="${colour}" text-anchor="middle">${text}</text>`;
}

/** A sheet: the same rows once on the light card and once on the dark one. */
function sheet(path, width, rowHeight, draw) {
  let content = '';
  Object.entries(THEMES).forEach(([, theme], index) => {
    const top = index * rowHeight;
    content += `<rect x="0" y="${top}" width="${width}" height="${rowHeight}" fill="${theme.card}"/>`;
    content += `<g transform="translate(0 ${top})">${draw(theme)}</g>`;
  });
  const height = rowHeight * 2;
  png(
    path,
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${width} ${height}" width="${width}" height="${height}">${content}</svg>`,
    width * 2
  );
}

// Every drawing as a file of its own.
for (const id of RANK_IDS) {
  write(`svg/rank-${id}.svg`, svg(shapes(rankArt(id))));
}
for (const [name, nodes] of Object.entries(GLYPHS)) {
  write(`svg/glyph-${name}.svg`, svg(glyph(nodes, '#101418'), 24));
}

// The ranks, large and at the sizes the app shows them.
const column = 112;
sheet('ranks.png', RANK_IDS.length * column, 250, (theme) =>
  RANK_IDS.map((id, index) => {
    const x = index * column;
    const art = shapes(rankArt(id));
    return (
      place(art, x + 8, 12, 96) +
      place(art, x + 28, 122, 56) +
      place(art, x + 12, 190, 40) +
      place(art, x + 66, 198, 24) +
      label(id, x + column / 2, 244, theme.muted)
    );
  }).join('')
);

// The glyphs, large and at the 20px of an icon tile, with the Lucide icons they sit next to.
const glyphs = [
  ...Object.entries(GLYPHS),
  ['dumbbell', lucide('dumbbell')],
  ['flame', lucide('flame')],
  ['timer', lucide('timer')],
  ['calendar-days', lucide('calendar-days')],
];
sheet('glyphs.png', glyphs.length * 100, 170, (theme) =>
  glyphs
    .map(([name, nodes], index) => {
      const x = index * 100;
      return (
        place(glyph(nodes, theme.text), x + 14, 12, 72, 24) +
        `<rect x="${x + 30}" y="100" width="40" height="40" rx="12" fill="${theme.secondary}"/>` +
        place(glyph(nodes, theme.muted), x + 40, 110, 20, 24) +
        label(name, x + 50, 160, theme.muted)
      );
    })
    .join('')
);

// A badge through its tiers: locked, on the way, and with every tier reached.
const states = [
  ['dumbbell', lucide('dumbbell'), 0, 7],
  ['dumbbell', lucide('dumbbell'), 3, 7],
  ['flame', lucide('flame'), 6, 6],
  ['sets', GLYPHS.sets, 2, 6],
  ['reps', GLYPHS.reps, 1, 5],
  ['push', GLYPHS.push, 2, 4],
  ['pull', GLYPHS.pull, 4, 4],
  ['legs', GLYPHS.legs, 1, 4],
  ['core', GLYPHS.core, 0, 4],
];
sheet('badges.png', states.length * 110, 190, (theme) =>
  states
    .map(([name, nodes, tier, tiers], index) => {
      const x = index * 110;
      const art = badge(nodes, tier, tiers, theme);
      return (
        place(art, x + 11, 10, 88) +
        place(art, x + 33, 112, 44) +
        label(`${name} ${tier}/${tiers}`, x + 55, 180, theme.muted)
      );
    })
    .join('')
);
