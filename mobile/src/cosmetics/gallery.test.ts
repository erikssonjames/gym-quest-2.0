import { AVATARS, avatarOf } from '@/ui/art/avatars';

import { portraitFor, portraits } from './catalog';
import { styleFor, styles } from './styles';

const files = jest.requireActual<{ readFileSync(path: string, encoding: string): string }>('fs');
const policy = files.readFileSync(
  '../backend/src/main/java/com/heroweight/cosmetics/PlayerLooks.java',
  'utf8'
);

it('keeps the artwork, unlock levels and server choices aligned', () => {
  expect(AVATARS).toHaveLength(12);
  expect(portraits.filter((item) => item.level)).toHaveLength(6);
  expect(portraits.filter((item) => !item.level)).toHaveLength(12);
  const items = [...AVATARS, ...portraits, ...styles];
  expect(new Set(items.map((item) => item.id)).size).toBe(items.length);
  for (const { id } of items) expect(policy).toContain(`"${id}"`);
  for (const { id, level } of portraits) {
    if (level) expect(policy).toContain(`"${id}", ${level}`);
    expect(portraitFor(id)?.source).toBeDefined();
    expect(avatarOf(id, 'guest')).toBe(avatarOf(undefined, 'guest'));
  }
});

it('keeps a unique illustration for each style and the original rank art as fallback', () => {
  expect(styles.filter((item) => item.premium)).toHaveLength(8);
  expect(styles.filter((item) => !item.premium)).toHaveLength(3);
  expect(styleFor('unknown').look).toBeUndefined();
  expect(new Set(styles.map((s) => s.look?.pattern[0].d)).size).toBe(styles.length);
});
