/**
 * The icons HeroWeight draws itself, for the things of the game no icon set has a drawing of: what
 * a quest counts and the four skills. They are drawn like the Lucide icons they sit next to, on a
 * 24-unit grid with a round 2-unit line, and reach the app through `app-icon.tsx` under the name
 * of what they mean.
 *
 * Nothing here is a figure of a person: at the 20px of an icon tile a body is a few crossing
 * lines. A movement is the thing that is moved and an arrow, a part of the body is its outline.
 */

/** One element of a glyph: the tag and its attributes, as Lucide describes its own icons. */
export type GlyphNode = ['path' | 'circle', Record<string, string>];

function paths(...ds: string[]): GlyphNode[] {
  return ds.map((d, index) => ['path', { d, key: `p${index}` }]);
}

export const GLYPHS = {
  /** Sets: a tally, four strokes and the one across. */
  sets: paths('M5 5v14', 'M9.67 5v14', 'M14.33 5v14', 'M19 5v14', 'M2.5 16 21.5 8'),
  /** Reps: a bar that goes up and comes down. */
  reps: paths('M7 12h10', 'M7 9v6', 'M17 9v6', 'M3.5 10.5v3', 'M20.5 10.5v3', 'm9 5 3-3 3 3', 'm9 19 3 3 3-3'),
  /** Skills trained: the four of them. */
  skills: paths(
    'M12 2 15.5 5.5 12 9 8.5 5.5Z',
    'M18.5 8.5 22 12 18.5 15.5 15 12Z',
    'M12 15 15.5 18.5 12 22 8.5 18.5Z',
    'M5.5 8.5 9 12 5.5 15.5 2 12Z'
  ),
  /** Push: a barbell pressed away. */
  push: paths('M6 5h12', 'M6 2.5v5', 'M18 2.5v5', 'M3 3.75v2.5', 'M21 3.75v2.5', 'M12 21.5V11', 'm8 15 4-4 4 4'),
  /** Pull: the bar of a cable, pulled down. */
  pull: paths('M12 2v4', 'M3 10l2.5-4h13L21 10', 'M12 11v10.5', 'm8 17.5 4 4 4-4'),
  /** Legs: the two of them, from the hips to the feet. */
  legs: paths(
    'M7.5 2.5h9l.5 15.5 2.2 1.6c.7.5.3 1.9-.6 1.9H13.5L12.5 9h-1l-1 12.5H5.4c-.9 0-1.3-1.4-.6-1.9L7 18z'
  ),
  /** Core: the waist, and what a strong one shows. */
  core: paths(
    'M5 2.5c.3 3.5 2 6 2 9.5 0 3.5-1 5.5-1 9.5',
    'M19 2.5c-.3 3.5-2 6-2 9.5 0 3.5 1 5.5 1 9.5',
    'M9.5 7.5h1',
    'M13.5 7.5h1',
    'M9.8 12h.7',
    'M13.5 12h.7',
    'M9.8 16.5h.7',
    'M13.5 16.5h.7'
  ),
} satisfies Record<string, GlyphNode[]>;

export type GlyphName = keyof typeof GLYPHS;
