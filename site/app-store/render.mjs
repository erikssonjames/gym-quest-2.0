// Draws the pictures for the App Store with the Chrome of this computer:
//   node site/build.mjs && node site/app-store/render.mjs
// Commit what it writes to `site/app-store/out`. It is uploaded by hand to App Store Connect: the
// screenshots of a display into the box for that display, in the order of their names. `header.png` and `search-results.png` go under Header and Search Results.
// Set CHROME to the browser's path if it is not found.
import { execFile } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { dirname, extname, join, normalize } from 'node:path';
import { fileURLToPath } from 'node:url';
import { promisify } from 'node:util';

/** What App Store Connect takes for the 6.9-inch iPhone. The pictures are laid out in this size. */
const WIDTH = 1320;
const HEIGHT = 2868;

const here = dirname(fileURLToPath(import.meta.url));
const dist = join(here, '../dist');
const chrome = [
  process.env.CHROME,
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
  '/usr/bin/google-chrome',
  '/usr/bin/chromium',
].find((path) => path && existsSync(path));
if (!chrome) {
  throw new Error('No Chrome found. Set CHROME to its path.');
}

const page = readFileSync(join(dist, 'index.html'), 'utf8');
const sprite = page.match(/<svg class="sprite"[\s\S]*?<\/symbol><\/svg>/)[0];
const ranks = [...page.matchAll(/<symbol id="rank-(\w+)"/g)].map(([, id]) => id);

/** A PNG says its width and height in its first bytes. */
function sizeOf(file) {
  const png = readFileSync(file);
  return { width: png.readUInt32BE(16), height: png.readUInt32BE(20) };
}

const status = `<div class="status"><time>9:41</time><i></i><svg viewBox="0 0 95 18" fill="currentColor">
<rect x="0" y="11" width="4" height="7" rx="1.2"/><rect x="6" y="8" width="4" height="10" rx="1.2"/><rect x="12" y="4.5" width="4" height="13.5" rx="1.2"/><rect x="18" y="1" width="4" height="17" rx="1.2"/>
<path d="M41 17.6l3.2-3.9a5 5 0 0 0-6.4 0zM35.6 11l1.7 2.1a7.6 7.6 0 0 1 7.4 0l1.7-2.1a10.3 10.3 0 0 0-10.8 0zM32 6.6l1.8 2.2a12.9 12.9 0 0 1 14.4 0L50 6.6a15.8 15.8 0 0 0-18 0z"/>
<rect x="60.75" y="1.75" width="28.5" height="14.5" rx="4.6" fill="none" stroke="currentColor" stroke-width="1.3" opacity=".45"/><rect x="62.8" y="3.8" width="24.4" height="10.4" rx="2.8"/><path d="M91 6.5v5a2.8 2.8 0 0 0 0-5z" opacity=".5"/></svg></div>`;

/**
 * The app on a phone. A screenshot of a real iPhone is as tall as the picture and brings its own
 * status bar; one from the browser is the 62 points shorter that the bar takes, and gets one drawn.
 */
function phone(screen, bar = '#f5f6f8') {
  const { width, height } = sizeOf(join(here, `screens/${screen}.png`));
  if (width !== WIDTH || (height !== HEIGHT && height !== HEIGHT - 186)) {
    throw new Error(`screens/${screen}.png is ${width} by ${height}. It has to be ${WIDTH} by ${HEIGHT}, or 186 shorter.`);
  }
  return `<div class="phone"><div class="glass" style="--bar:${bar}">${height === HEIGHT ? '' : status}<img src="/screens/${screen}.png"></div></div>`;
}

const emblem = (id, size, x, y) =>
  `<svg style="width:${size}px;left:${x - size / 2}px;top:${y - size / 2}px"><use href="#rank-${id}"/></svg>`;

/** Every rank, on an arch from the lower left over the top to the lower right. */
function arch() {
  // The highest stands in the middle, and the others take turns to the left and the right of it.
  const sides = ranks.slice(0, -1).reverse();
  const placed = sides.map((id, i) => {
    const step = Math.floor(i / 2) + 1;
    const x = [0, 222, 368, 474, 550, 608][step];
    return emblem(id, [0, 220, 164, 126, 100, 80][step], 660 + (i % 2 ? x : -x), [0, 930, 962, 990, 1012, 1030][step]);
  });
  return `<div class="emblems">${placed.join('')}${emblem(ranks.at(-1), 330, 660, 895)}</div>`;
}

// What is said here is what the store listing says (docs/store-listing.md): change both.
const shots = [
  {
    name: 'quest',
    ground: 'legend',
    look: 'first',
    title: 'Turn your training into a quest',
    behind: () => `<div class="emblems">${emblem('champion', 270, 152, 850)}${emblem('diamond', 270, 1168, 850)}</div>`,
    screen: ['train'],
  },
  {
    name: 'log',
    ground: 'diamond',
    title: 'Log every set with a tap',
    text: 'Weight, reps or time. Works without a connection.',
    screen: ['session', '#ffffff'],
  },
  {
    name: 'xp',
    ground: 'master',
    title: 'Every set earns XP',
    text: 'And your new personal records are worked out for you.',
    screen: ['earned'],
  },
  {
    name: 'ranks',
    ground: 'legend',
    look: 'arch',
    title: 'Climb from Novice to Legend',
    text: 'Eleven ranks. Four skills. Levels without a cap.',
    behind: arch,
    screen: ['profile'],
  },
  {
    name: 'quests',
    ground: 'platinum',
    title: 'New quests every day',
    text: 'Daily, weekly, and a streak to keep alive.',
    screen: ['quests'],
  },
  {
    name: 'leaderboards',
    ground: 'champion',
    title: 'Leaderboards you can trust',
    text: 'Every place is on video, checked by a reviewer.',
    screen: ['board'],
  },
  {
    name: 'records',
    ground: 'steel',
    title: 'See yourself get stronger',
    text: 'Your best sets, and how you got there.',
    screen: ['record'],
  },
  {
    name: 'friends',
    ground: 'gold',
    title: 'Train with others',
    text: 'Follow players, react and comment.',
    screen: ['feed'],
  },
];

/** Every rank from edge to edge, the highest in the middle and the largest. */
function parade() {
  const [middle, ...others] = ranks.toReversed();
  // How far from the middle, how large and how far down each pair stands. The first two pairs are in the safe area.
  const pairs = [[425, 420, 860], [685, 272, 905], [985, 262, 930], [1290, 250, 950], [1590, 236, 970]];
  const placed = others.map((id, i) => {
    const [x, size, y] = pairs[Math.floor(i / 2)];
    return emblem(id, size, 1920 + (i % 2 ? x : -x), y);
  });
  return `<div class="emblems">${placed.join('')}${emblem(middle, 650, 1920, 824)}</div>`;
}

// The two creative assets of the product page. Each has a part that every device shows, in pixels of the
// picture; the rest is cut off on some of them. Whatever has to be seen goes into that part.
// https://developer.apple.com/help/app-store-connect/reference/app-information/creative-assets-specifications/
const assets = [
  {
    name: 'header',
    width: 3840,
    height: 1646,
    body: () => `<div class="asset m-legend"><svg class="pattern"><use href="#pattern-legend"/></svg>${parade()}</div>`,
  },
  {
    name: 'search-results',
    width: 3840,
    height: 2560,
    body: () => `<div class="asset search m-master"><svg class="pattern"><use href="#pattern-master"/></svg>
<h1>Every set<br>earns XP</h1>${phone('earned')}</div>`,
  },
];

function shot({ ground, look = '', title, text, behind, screen }) {
  const name = look === 'first' ? '<div class="name"><img src="/icon.png">HeroWeight</div>' : '';
  return `<div class="shot ${look} m-${ground}"><svg class="pattern"><use href="#pattern-${ground}"/></svg>
<div class="words">${name}<h1>${title}</h1>${text ? `<p>${text}</p>` : ''}</div>
${behind?.() ?? ''}${phone(...screen)}</div>`;
}

/** The boxes for screenshots in App Store Connect. Each takes its own sizes and refuses the others. */
const displays = [
  { folder: '6.9-inch', width: WIDTH, height: HEIGHT },
  { folder: '6.3-inch', width: 1206, height: 2622 },
];

const pictures = [
  ...displays.flatMap(({ folder, width, height }) =>
    shots.map((one, index) => ({
      name: `${folder}/${index + 1}-${one.name}`,
      width,
      height,
      // Its shape differs by a pixel or two, which the lower edge takes.
      body: () => `<div style="zoom:${width / WIDTH};--height:${Math.ceil((height * WIDTH) / width)}px">${shot(one)}</div>`,
    }))
  ),
  ...assets,
];

const html = ({ body }) => `<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="color-scheme" content="light">
<link rel="stylesheet" href="/style.css"><link rel="stylesheet" href="/shots.css"></head><body>${sprite}${body()}</body></html>`;

const TYPES = { '.css': 'text/css', '.png': 'image/png', '.woff2': 'font/woff2' };
const server = createServer((request, response) => {
  const path = normalize(new URL(request.url, 'http://localhost').pathname).replaceAll('\\', '/');
  const picture = pictures[Number(path.slice(1))];
  if (path.length > 1 && picture) {
    response.setHeader('Content-Type', 'text/html; charset=utf-8');
    response.end(html(picture));
    return;
  }
  const file = join(path === '/shots.css' || path.startsWith('/screens/') ? here : dist, path);
  if (!existsSync(file) || !TYPES[extname(file)]) {
    response.writeHead(404).end();
    return;
  }
  response.setHeader('Content-Type', TYPES[extname(file)]);
  response.end(readFileSync(file));
});
await new Promise((ready) => server.listen(0, '127.0.0.1', ready));
const { port } = server.address();

displays.forEach(({ folder }) => mkdirSync(join(here, 'out', folder), { recursive: true }));
await Promise.all(
  pictures.map(async ({ name, width, height }, index) => {
    const out = join(here, `out/${name}.png`);
    // A profile of its own, so it neither touches nor waits for the browser somebody is using.
    const profile = mkdtempSync(join(tmpdir(), 'heroweight-shot-'));
    await promisify(execFile)(chrome, [
      '--headless',
      '--hide-scrollbars',
      '--no-first-run',
      '--force-device-scale-factor=1',
      '--virtual-time-budget=4000',
      `--user-data-dir=${profile}`,
      `--window-size=${width},${height}`,
      `--screenshot=${out}`,
      `http://127.0.0.1:${port}/${index}`,
    ]);
    const drawn = sizeOf(out);
    if (drawn.width !== width || drawn.height !== height) {
      throw new Error(`${out} is ${drawn.width} by ${drawn.height}, not ${width} by ${height}`);
    }
    rmSync(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
    console.log(out);
  })
);
server.close();
