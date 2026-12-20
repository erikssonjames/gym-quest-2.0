import type { RankCard } from '@/ui/art/rank-cards';
import { disc, sparkle } from '@/ui/art/shapes';

const scenes: Record<string, number> = {
  ancient: require('../../assets/cards/ancient.webp'),
  aurora: require('../../assets/cards/aurora.webp'),
  cyberpunk: require('../../assets/cards/cyberpunk.webp'),
  frozen: require('../../assets/cards/frozen.webp'),
  holographic: require('../../assets/cards/holographic.webp'),
  molten: require('../../assets/cards/molten.webp'),
  obsidian: require('../../assets/cards/obsidian.webp'),
  supernova: require('../../assets/cards/supernova.webp'),
};

function surface(
  id: string,
  name: string,
  premium: boolean,
  colours: string[],
  accent: string,
  motif: string,
  detail: string
) {
  const look: RankCard = {
    surface: colours,
    scene: premium ? { id, source: scenes[id] } : undefined,
    edge: [accent, colours[1]],
    edgeWidth: premium ? 3 : 1,
    text: '#ffffff',
    quiet: '#e2e8f0',
    bar: accent,
    track: '#475569',
    pattern: [
      { d: motif, fill: accent, opacity: 0.17 },
      { d: detail, fill: accent, opacity: 0.32 },
    ],
    sheen: premium,
  };
  return { id, name, premium, look };
}

const stars = Array.from({ length: 28 }, (_, i) => sparkle((i * 73) % 360, (i * 43) % 180, (i % 4) + 1)).join(
  ''
);

export const styles = [
  { id: 'classic', name: 'Classic', premium: false, look: undefined },
  surface(
    'tide',
    'Tide',
    false,
    ['#063747', '#081526'],
    '#5eead4',
    'M0 108 Q70 50 180 120 T360 84 V180 H0Z',
    'M0 165 Q130 94 240 160 T360 130 V180 H0Z'
  ),
  surface(
    'dusk',
    'Dusk',
    false,
    ['#412048', '#1d1638'],
    '#f9a8d4',
    disc(300, 86, 82),
    'M0 180 L160 84 L220 132 L310 59 L360 92 V180Z'
  ),
  surface(
    'obsidian',
    'Obsidian',
    true,
    ['#080809', '#27252b', '#060809'],
    '#ffda88',
    'M110 180 L280 0 H350 L205 180Z M290 180 L360 95 V180Z',
    'M0 8 H276 L112 180 H109 L270 10 H0Z M360 18 L216 180 H213 L360 14Z'
  ),
  surface(
    'supernova',
    'Supernova',
    true,
    ['#241440', '#361455', '#071127'],
    '#c4b5fd',
    disc(292, 46, 61) + sparkle(292, 46, 124),
    stars
  ),
  surface(
    'molten',
    'Molten',
    true,
    ['#421616', '#220d16', '#471808'],
    '#ffad62',
    'M130 0 L200 48 L163 90 L221 180 H0 V0Z M360 54 L238 110 L269 180 H360Z',
    'M130 0 L211 46 L175 93 L221 180 L160 89 L194 50Z M360 53 L225 109 L262 180 L243 112Z'
  ),
  surface(
    'aurora',
    'Aurora',
    true,
    ['#08222a', '#06333c', '#21154b'],
    '#72ffca',
    'M0 0 H360 V70 Q310 4 216 79 T0 120Z',
    'M0 120 Q125 145 216 79 T360 70 Q314 23 220 96 T0 120Z' + stars
  ),
  surface(
    'holographic',
    'Holographic',
    true,
    ['#323061', '#123b43', '#451749'],
    '#9bf3ff',
    'M0 0 L180 30 L310 180 L54 164Z M360 0 L180 30 L295 88Z',
    'M0 0 L180 30 L55 40Z M295 88 L360 0 L335 75Z M310 180 L360 140 V180Z'
  ),
  surface(
    'cyberpunk',
    'Cyberpunk',
    true,
    ['#210c42', '#431435', '#081230'],
    '#ff87da',
    disc(267, 66, 54),
    'M110 180 V105 H147 V70 H162 V45 H175 V124 H210 V88 H244 V130 H272 V106 H295 V30 H310 V68 H329 V120 H360 V180Z'
  ),
  surface(
    'frozen',
    'Frozen',
    true,
    ['#08233d', '#143759', '#101e37'],
    '#87eaff',
    'M110 180 L188 70 L191 180 L250 11 L296 180 L347 66 L360 180Z',
    'M250 11 L191 180 H238Z M347 66 L296 180 H318Z M188 70 L110 180 H161Z'
  ),
  surface(
    'ancient',
    'Ancient',
    true,
    ['#38291d', '#151f22', '#14382e'],
    '#f1d48a',
    disc(286, 80, 77),
    'M286 4 L355 80 L286 156 L217 80Z M286 12 L224 80 L286 148 L348 80Z M283 34 L318 65 L291 88 V124 H283Z M291 51 V78 L307 65Z'
  ),
];

export function styleFor(id?: string) {
  return styles.find((style) => style.id === id) ?? styles[0];
}
