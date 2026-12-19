// Draws the ad images and the preview of a shared link with the Chrome of this computer:
//   node site/build.mjs && node site/ads/render.mjs
// Commit what it writes: `site/ads/out/*.png` to post by hand, and `site/public/img/og.png`, which
// the page names. Set CHROME to the browser's path if it is not found.
import { execFile } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { dirname, extname, join, normalize } from 'node:path';
import { fileURLToPath } from 'node:url';
import { promisify } from 'node:util';

const ads = dirname(fileURLToPath(import.meta.url));
const dist = join(ads, '../dist');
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

const use = (id, style = '') => `<svg style="${style}"><use href="#${id}"/></svg>`;
const phone = (picture) => `<div class="phone"><img src="/img/${picture}.webp"></div>`;
const earned =
  `<div class="earned"><span class="earned-label">Workout complete</span><b>+900 XP</b>` +
  ['a', 'b', 'c'].map((spark) => `<svg class="spark spark-${spark}"><use href="#sparkle"/></svg>`).join('') +
  `<span class="earned-skill">Push 900</span></div>`;

/** All the ranks: in a square they go up to the right, in a story the last one stands on the others. */
function climbers(format) {
  const placed =
    format === 'square'
      ? ranks.map((id, i) => ({ id, size: 84 + i * 11, x: 28 + i * 83, y: 866 - i * 41 }))
      : [
          { ids: ranks.slice(10), size: 430, y: 975 },
          { ids: ranks.slice(7, 10), size: 260, y: 1350 },
          { ids: ranks.slice(3, 7), size: 190, y: 1580 },
          { ids: ranks.slice(0, 3), size: 140, y: 1755 },
        ].flatMap(({ ids, size, y }) =>
          ids.map((id, i) => ({ id, size, x: 540 + (i - ids.length / 2) * size * 1.12 + size * 0.06, y }))
        );
  return `<div class="climbers" style="inset:0">${placed
    .map(({ id, size, x, y }) => use(`rank-${id}`, `width:${size}px;left:${x}px;top:${y}px`))
    .join('')}</div>`;
}

const messages = {
  xp: {
    ground: 'diamond',
    title: 'Push day<br>just paid<br>900 XP.',
    text: 'Log your sets. Finish quests. Level up.',
    picture: () => phone('session') + earned,
  },
  ranks: {
    ground: 'legend',
    title: 'Everybody starts as<br>a Novice.',
    text: 'Eleven ranks to climb, one set at a time.',
    picture: climbers,
  },
  leaderboard: {
    ground: 'gold',
    title: '130 kg?<br>Show us<br>the video.',
    text: 'Every place on the leaderboard is on video, checked by a person.',
    picture: () => phone('leaderboard'),
  },
};
const link = {
  ground: 'legend',
  title: 'Turn your training into a quest.',
  text: 'A workout log you play. Coming to iPhone.',
  picture: () => phone('train'),
};

const jobs = Object.entries(messages).flatMap(([name, message]) => [
  { name, message, format: 'square', width: 1080, height: 1080, out: join(ads, `out/${name}-square.png`) },
  { name, message, format: 'story', width: 1080, height: 1920, out: join(ads, `out/${name}-story.png`) },
]);
jobs.push({ name: 'link', message: link, format: 'link', width: 1200, height: 630, out: join(ads, '../public/img/og.png') });

function html({ name, message, format }) {
  return `<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="color-scheme" content="light">
<link rel="stylesheet" href="/style.css"><link rel="stylesheet" href="/ad.css"></head><body>${sprite}
<div class="ad ${format} ${name}-ad m-${message.ground}">
<svg class="pattern"><use href="#pattern-${message.ground}"/></svg>
${message.picture(format)}
<div class="words"><div class="brand"><img src="/icon.png">HeroWeight</div>
<h1>${message.title}</h1><p>${message.text}</p><span class="soon">Coming to iPhone</span></div>
</div></body></html>`;
}

const TYPES = { '.css': 'text/css', '.png': 'image/png', '.webp': 'image/webp', '.woff2': 'font/woff2' };
const server = createServer((request, response) => {
  const path = normalize(new URL(request.url, 'http://localhost').pathname);
  const job = jobs[Number(path.slice(1))];
  if (path.length > 1 && job) {
    response.setHeader('Content-Type', 'text/html; charset=utf-8');
    response.end(html(job));
    return;
  }
  const file = path.endsWith('ad.css') ? join(ads, 'ad.css') : join(dist, path);
  if (!existsSync(file) || !TYPES[extname(file)]) {
    response.writeHead(404).end();
    return;
  }
  response.setHeader('Content-Type', TYPES[extname(file)]);
  response.end(readFileSync(file));
});
await new Promise((ready) => server.listen(0, '127.0.0.1', ready));
const { port } = server.address();

mkdirSync(join(ads, 'out'), { recursive: true });
await Promise.all(
  jobs.map(async ({ width, height, out }, index) => {
    // A profile of its own, so it neither touches nor waits for the browser somebody is using.
    const profile = mkdtempSync(join(tmpdir(), 'heroweight-ad-'));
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
    const png = readFileSync(out);
    if (png.readUInt32BE(16) !== width || png.readUInt32BE(20) !== height) {
      throw new Error(`${out} is ${png.readUInt32BE(16)} by ${png.readUInt32BE(20)}, not ${width} by ${height}`);
    }
    rmSync(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
    console.log(out);
  })
);
server.close();
