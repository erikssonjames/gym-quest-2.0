// Builds the landing page into `site/dist`. Run with `node site/build.mjs`; it needs no packages.
//
// The page shows the game's own art, so the art is drawn here from the same files as in the app
// (`mobile/src/ui/art`), and the ranks and their levels come from the rules of the game. A rank
// the app does not have can never be on the page.
import { createHash } from 'node:crypto';
import { cpSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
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

const site = dirname(fileURLToPath(import.meta.url));
const repo = join(site, '..');

const { ART_BOX, sparkle } = await import('../mobile/src/ui/art/shapes.ts');
const { rankArt } = await import('../mobile/src/ui/art/ranks.ts');
const { CARD_BOX, rankCard } = await import('../mobile/src/ui/art/rank-cards.ts');
const { GLYPHS } = await import('../mobile/src/ui/art/glyphs.ts');

const config = JSON.parse(readFileSync(join(site, 'site.config.json'), 'utf8'));
const { ranks } = JSON.parse(readFileSync(join(repo, 'backend/src/test/resources/progression/rules.json'), 'utf8'));

const escape = (text) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/"/g, '&quot;');

// Every drawing is defined once, in a sprite at the top of the page, and placed with <use>.
const attributes = (attrs) =>
  Object.entries(attrs)
    .filter(([name]) => name !== 'key')
    .map(([name, value]) => ` ${name}="${value}"`)
    .join('');

const emblems = ranks.map(
  ({ id }) =>
    `<symbol id="rank-${id}" viewBox="0 0 ${ART_BOX} ${ART_BOX}">${rankArt(id)
      .map(({ d, fill }) => `<path d="${d}" fill="${fill}"/>`)
      .join('')}</symbol>`
);
const cards = ranks.map(({ id, level }) => ({ id, card: rankCard(id, level) })).filter(({ card }) => card);
const patterns = cards.map(
  ({ id, card }) =>
    `<symbol id="pattern-${id}" viewBox="0 0 ${CARD_BOX.width} ${CARD_BOX.height}" preserveAspectRatio="xMaxYMid slice">${card.pattern
      .map(({ d, fill, opacity }) => `<path d="${d}" fill="${fill}" opacity="${opacity}"/>`)
      .join('')}</symbol>`
);
const glyphs = Object.entries(GLYPHS).map(
  ([name, nodes]) =>
    `<symbol id="glyph-${name}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${nodes
      .map(([tag, attrs]) => `<${tag}${attributes(attrs)}/>`)
      .join('')}</symbol>`
);
const sprite =
  `<svg class="sprite" aria-hidden="true" focusable="false">${[...emblems, ...patterns, ...glyphs].join('')}` +
  `<symbol id="sparkle" viewBox="0 0 16 16"><path d="${sparkle(8, 8, 16)}" fill="currentColor"/></symbol></svg>`;

// What each rank's card is made of, as a class that sets the colours of whatever wears it.
const materials = cards
  .map(
    ({ id, card }) => `.m-${id} {
  --m-surface: linear-gradient(to bottom right, ${card.surface.join(', ')});
  --m-edge: linear-gradient(${card.edge.join(', ')});
  --m-edge-width: ${card.edgeWidth}px;
  --m-text: ${card.text};
  --m-quiet: ${card.quiet};
  --m-bar: ${card.bar};
  --m-track: ${card.track};
}`
  )
  .join('\n');

const use = (id, className) => `<svg class="${className}" aria-hidden="true" focusable="false"><use href="#${id}"/></svg>`;

const stairs = ranks
  .map(
    ({ id, name, level }) =>
      `<li class="stair">${use(`rank-${id}`, 'stair-emblem')}<b>${escape(name)}</b><span>Level ${level}</span></li>`
  )
  .join('\n          ');

// The card that climbs while the page is scrolled: one layer for each rank, of which one shows.
const climb = `<div class="climb" aria-hidden="true" data-ranks="${escape(JSON.stringify(ranks))}">
      ${ranks
        .map(
          ({ id }) =>
            `<div class="climb-ground m-${id}" data-rank="${id}">${id === ranks[0].id ? '' : use(`pattern-${id}`, 'pattern')}${use(`rank-${id}`, 'climb-emblem')}</div>`
        )
        .join('\n      ')}
      <div class="climb-text"><b class="climb-level">Level 1</b><span class="climb-next"></span></div>
      <div class="climb-track"><div class="climb-bar"></div></div>
    </div>`;

// Until there is a listing there is nothing to press, so it is a sentence and not a button.
const cta = config.appStoreUrl
  ? `<a class="cta" href="${escape(config.appStoreUrl)}">Get it on the App Store</a>`
  : `<p class="cta cta-soon">Coming to iPhone</p>`;

const dist = join(site, 'dist');
rmSync(dist, { recursive: true, force: true });
mkdirSync(dist, { recursive: true });
cpSync(join(site, 'public'), dist, { recursive: true });
cpSync(join(repo, 'mobile/assets/images/favicon.png'), join(dist, 'favicon.png'));
cpSync(join(repo, 'mobile/assets/images/icon.png'), join(dist, 'icon.png'));

/** Writes a file and returns its address, which changes with what is in it. */
function asset(name, content) {
  writeFileSync(join(dist, name), content);
  return `/${name}?v=${createHash('sha256').update(content).digest('hex').slice(0, 10)}`;
}

const values = {
  url: config.url,
  legal: config.legalUrl,
  style: asset('style.css', `${readFileSync(join(site, 'src/style.css'), 'utf8')}\n${materials}\n`),
  script: asset('climb.js', readFileSync(join(site, 'src/climb.js'))),
  sprite,
  stairs,
  climb,
  cta,
};

for (const page of ['index.html', '404.html']) {
  const html = readFileSync(join(site, 'src', page), 'utf8')
    .replace(/\{\{use:([\w-]+) ([\w -]+)\}\}/g, (_, id, className) => use(id, className))
    .replace(/\{\{(\w+)\}\}/g, (whole, name) => {
      if (!(name in values)) {
        throw new Error(`${page} asks for ${whole}, which the build does not have`);
      }
      return values[name];
    });
  for (const [, id] of html.matchAll(/<use href="#([\w-]+)"/g)) {
    if (!html.includes(`id="${id}"`)) {
      throw new Error(`${page} places the drawing ${id}, which does not exist`);
    }
  }
  writeFileSync(join(dist, page), html);
}
console.log('site/dist');
