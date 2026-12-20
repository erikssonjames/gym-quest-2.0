// Coordinates are in the same 200 × 200 crop as the portrait. The illustration stays
// still. Only the light on the painted features and the atmosphere around it move.
type Mote = 'ember' | 'snow' | 'petal' | 'star' | 'stone' | 'mist' | 'spark' | 'leaf' | 'bubble' | 'rain';

export type Effect = {
  color: string;
  mote: Mote;
  eyes: [number, number][];
  trace: string;
  signature: 'flare' | 'bolt' | 'scan' | 'rays' | 'orbit' | 'flicker';
};

export const effects: Partial<Record<string, Effect>> = {
  inferno: {
    color: '#ff680b',
    mote: 'ember',
    eyes: [
      [96, 87],
      [134, 89],
    ],
    signature: 'flicker',
    trace:
      'M102 80L116 98L104 91L88 86 M124 96L144 84 M118 95L117 124 M61 150L94 160L112 183L130 171L151 192',
  },
  glacier: {
    color: '#65eaff',
    mote: 'snow',
    eyes: [
      [81, 74],
      [126, 73],
    ],
    signature: 'scan',
    trace: 'M55 61L44 24L81 53 M91 25L104 59L119 22 M135 55L158 21L152 58 M63 158L94 192L117 169',
  },
  ronin: {
    color: '#ffac54',
    mote: 'petal',
    eyes: [[124, 87]],
    signature: 'scan',
    trace: 'M68 29Q115 76 162 56Q181 46 184 26 M104 68L158 89 M95 72L69 103L38 96',
  },
  astral: {
    color: '#b174ff',
    mote: 'star',
    eyes: [
      [85, 66],
      [130, 64],
    ],
    signature: 'orbit',
    trace: 'M40 89L80 34L111 12L148 38L176 76 M101 19L110 10L119 19L110 28Z',
  },
  titan: {
    color: '#ffb522',
    mote: 'stone',
    eyes: [
      [102, 47],
      [150, 61],
    ],
    signature: 'flare',
    trace:
      'M119 22L135 19L139 30L126 27L132 39 M100 59L91 56L86 63L95 70L87 87 M9 166L28 145L63 155L47 179L32 182L25 161L45 159',
  },
  phantom: {
    color: '#dc62ff',
    mote: 'mist',
    eyes: [
      [90, 90],
      [135, 91],
    ],
    signature: 'flare',
    trace: 'M42 94Q89 66 124 48Q147 50 176 91 M81 86L99 92 M127 93L144 87',
  },
  solar: {
    color: '#ffce47',
    mote: 'spark',
    eyes: [
      [104, 64],
      [139, 71],
    ],
    signature: 'rays',
    trace: 'M31 58A70 70 0 0 1 169 62 M117 36L128 32L137 43L131 51L119 46Z M61 127L74 109L69 138',
  },
  cyber: {
    color: '#18ffed',
    mote: 'spark',
    eyes: [
      [116, 68],
      [151, 81],
    ],
    signature: 'scan',
    trace: 'M86 56L113 47L160 65L169 77L161 98L140 79L119 85L86 74Z M129 141L168 145L156 179',
  },
  wildheart: {
    color: '#bcff58',
    mote: 'leaf',
    eyes: [[111, 63]],
    signature: 'flare',
    trace: 'M26 88L34 73L48 88L38 104Z M92 43L109 35L114 50 M121 156L135 169L119 183L110 164Z',
  },
  abyss: {
    color: '#39e8ff',
    mote: 'bubble',
    eyes: [
      [103, 62],
      [144, 69],
    ],
    signature: 'orbit',
    trace: 'M70 116Q87 98 99 90 M98 110Q105 132 131 142T151 179 M141 100Q156 115 189 111',
  },
  storm: {
    color: '#75caff',
    mote: 'rain',
    eyes: [
      [115, 55],
      [146, 66],
    ],
    signature: 'bolt',
    trace:
      'M40 13L50 31L31 49L16 68L42 61L23 92 M32 48L8 45 M161 12L180 27L169 49L183 65L172 83L182 103 M179 28L195 15 M110 60L98 72L106 73L94 98',
  },
  'ember-fox': {
    color: '#ff7628',
    mote: 'ember',
    eyes: [[127, 70]],
    signature: 'flicker',
    trace: 'M62 36L89 67L77 46 M99 88Q117 76 139 80 M44 134Q61 118 80 119L68 131Q83 125 96 128',
  },
};
