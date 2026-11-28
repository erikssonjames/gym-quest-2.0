// Draws the GymQuest mark and writes every image that carries it: the app icons, the splash images
// and the favicon. Run with `pnpm brand` after changing anything here, and commit the results.
//
// The mark is a dumbbell tilted upwards with two sparkles: the training, and what it pays out. The
// same shapes are drawn in the app by `src/ui/brand-mark.tsx`; change both together.
import { Resvg } from '@resvg/resvg-js';
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');

// Design system colours: primary and primaryText in the light theme, then in the dark theme.
const ORANGE = '#d0450b';
const ON_ORANGE = '#ffffff';
const ORANGE_DARK = '#ff7a2f';
const ON_ORANGE_DARK = '#101418';

/** How much larger the mark is drawn on a full-bleed icon than on its tile. */
const ICON_SCALE = 1.1;

const SIZE = 1024;
const CENTRE = SIZE / 2;

/** The four-point star of the reward layer, in a 16-unit box. */
const SPARKLE = 'M8 0C8.6 5 11 7.4 16 8 11 8.6 8.6 11 8 16 7.4 11 5 8.6 0 8 5 7.4 7.4 5 8 0Z';

/** A sparkle of `size` centred on (cx, cy). */
function sparkle(cx, cy, size) {
  const scale = size / 16;
  return `<path transform="translate(${cx - size / 2} ${cy - size / 2}) scale(${scale})" d="${SPARKLE}"/>`;
}

/** The mark on a 1024 canvas, a little over half its width, in one colour. */
function mark(colour) {
  return `<g fill="${colour}">
    <g transform="rotate(-45 ${CENTRE} ${CENTRE})">
      <rect x="168" y="478" width="688" height="68" rx="34"/>
      <rect x="200" y="392" width="76" height="240" rx="34"/>
      <rect x="300" y="332" width="88" height="360" rx="36"/>
      <rect x="636" y="332" width="88" height="360" rx="36"/>
      <rect x="748" y="392" width="76" height="240" rx="34"/>
    </g>
    ${sparkle(296, 296, 176)}
    ${sparkle(708, 708, 100)}
  </g>`;
}

/** The mark scaled around the centre of the canvas. */
function scaled(content, factor) {
  const offset = CENTRE * (1 - factor);
  return `<g transform="translate(${offset} ${offset}) scale(${factor})">${content}</g>`;
}

function svg(content) {
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${SIZE} ${SIZE}" width="${SIZE}" height="${SIZE}">${content}</svg>\n`;
}

/** The mark on its square with rounded corners, as the app draws it on the sign-in screens. */
function tile(fill, colour, tileSize) {
  const inset = (SIZE - tileSize) / 2;
  const radius = tileSize * 0.225;
  return (
    `<rect x="${inset}" y="${inset}" width="${tileSize}" height="${tileSize}" rx="${radius}" fill="${fill}"/>` +
    scaled(mark(colour), tileSize / SIZE)
  );
}

function write(path, data) {
  const target = join(root, path);
  mkdirSync(dirname(target), { recursive: true });
  writeFileSync(target, data);
  console.log(path);
}

function png(path, content, width) {
  const image = new Resvg(svg(content), { fitTo: { mode: 'width', value: width } }).render();
  write(path, image.asPng());
}

// The icon everywhere a platform has no format of its own. Square and full-bleed: the platform
// rounds the corners.
png('assets/images/icon.png', `<rect width="${SIZE}" height="${SIZE}" fill="${ORANGE}"/>${scaled(mark(ON_ORANGE), ICON_SCALE)}`, 1024);

// Android adaptive icon. The launcher shows the middle two thirds of the foreground at most, so the
// mark is drawn smaller there. The background is a flat colour, set in app.json.
png('assets/images/android-icon-foreground.png', scaled(mark(ON_ORANGE), 0.66), 1024);
png('assets/images/android-icon-monochrome.png', scaled(mark('#ffffff'), 0.66), 1024);

// iOS reads the icon from an Icon Composer document: this layer on the fill set in icon.json.
write('assets/expo.icon/Assets/mark.svg', svg(scaled(mark(ON_ORANGE), ICON_SCALE)));

// Splash. Android 12 and later cut the image to a circle, so the tile keeps clear of the corners.
png('assets/images/splash-icon.png', tile(ORANGE, ON_ORANGE, 600), 1024);
png('assets/images/splash-icon-dark.png', tile(ORANGE_DARK, ON_ORANGE_DARK, 600), 1024);

png('assets/images/favicon.png', tile(ORANGE, ON_ORANGE, 1024), 96);
