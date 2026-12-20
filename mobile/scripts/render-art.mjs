// Draws the game's own artwork outside the app: every rank emblem, badge emblem, glyph and avatar as an SVG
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
const { AVATARS } = await import('../src/ui/art/avatars.ts');
const { CARD_BOX, RANK_CARD_IDS, rankCard } = await import('../src/ui/art/rank-cards.ts');
const { GLYPHS } = await import('../src/ui/art/glyphs.ts');
const { BODY, BODY_OUTLINE, musclesOn } = await import('../src/ui/art/body.ts');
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

for (const avatar of AVATARS) {
  write(`svg/avatar-${avatar.id}.svg`, svg(`<rect width="64" height="64" fill="${avatar.ground}"/>${shapes(avatar.shapes)}`));
}

// The avatars, large and at the 40px of a row, cut out as the app cuts them.
const avatarColumn = 112;
sheet('avatars.png', AVATARS.length * avatarColumn, 180, (theme) =>
  `<defs><clipPath id="disc"><circle cx="32" cy="32" r="32"/></clipPath></defs>` +
  AVATARS.map((avatar, index) => {
    const x = index * avatarColumn;
    const art = `<g clip-path="url(#disc)"><rect width="64" height="64" fill="${avatar.ground}"/>${shapes(avatar.shapes)}</g>`;
    return (
      place(art, x + 8, 12, 96) + place(art, x + 36, 118, 40) + label(avatar.name, x + avatarColumn / 2, 174, theme.muted)
    );
  }).join('')
);

// The ground of the level card at every rank, and beyond the last one.
const cards = [
  ...RANK_CARD_IDS.map((id) => [id, 1]),
  ...[100, 125, 150, 175, 200].map((level) => ['legend', level]),
];
sheet('rank-cards.png', 4 * 380, 4 * 205, (theme) =>
  cards
    .map(([id, level], index) => {
      const card = rankCard(id, level);
      const x = 10 + (index % 4) * 380;
      const y = 10 + Math.floor(index / 4) * 205;
      const stops = card.surface
        .map((colour, at) => `<stop offset="${at / (card.surface.length - 1)}" stop-color="${colour}"/>`)
        .join('');
      const name = `${id}-${level}`;
      return (
        `<defs><linearGradient id="${name}" x1="0" y1="0" x2="1" y2="1">${stops}</linearGradient>` +
        `<clipPath id="clip-${name}"><rect width="${CARD_BOX.width}" height="${CARD_BOX.height}" rx="16"/></clipPath></defs>` +
        `<g transform="translate(${x} ${y})"><g clip-path="url(#clip-${name})">` +
        `<rect width="${CARD_BOX.width}" height="${CARD_BOX.height}" fill="url(#${name})"/>` +
        card.pattern.map((shape) => `<path d="${shape.d}" fill="${shape.fill}" opacity="${shape.opacity}"/>`).join('') +
        `</g>${place(shapes(rankArt(id)), 20, 24, 64)}` +
        `<text x="100" y="62" font-family="sans-serif" font-size="22" font-weight="700" fill="${card.text}">${name}</text>` +
        `<text x="100" y="84" font-family="sans-serif" font-size="13" fill="${card.quiet}">1,200 XP to go</text>` +
        `<rect x="20" y="120" width="320" height="10" rx="5" fill="${card.track}"/><rect x="20" y="120" width="190" height="10" rx="5" fill="${card.bar}"/></g>` +
        label('', x, y, theme.muted)
      );
    })
    .join('')
);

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

// The body, front and back: every muscle at once, and each at one of the four strengths the app uses.
sheet('body.png', 900, 440, (theme) =>
  ['front', 'back']
    .flatMap((side, index) =>
      [false, true].map((graded, row) => {
        const outline = BODY_OUTLINE.map((d) => `<path d="${d}" fill="${theme.secondary}"/>`).join('');
        const muscles = musclesOn(side)
          .map(({ d }, nth) => {
            const strength = graded ? [0, 0.3, 0.5, 0.75, 1][nth % 5] : 1;
            return (
              `<path d="${d}" fill="${theme.border}"/>` +
              `<path d="${d}" fill="${theme.xp}" fill-opacity="${strength}" stroke="${theme.card}" stroke-width="0.6"/>`
            );
          })
          .join('');
        const x = 10 + (index * 2 + row) * 222;
        return `<svg x="${x}" y="10" width="200" height="416" viewBox="0 0 ${BODY.width} ${BODY.height}">${outline}${muscles}</svg>`;
      })
    )
    .join('')
);
