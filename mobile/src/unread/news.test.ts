import type { Sanction } from '@/moderation/api';
import type { Badge } from '@/quests/api';
import type { Post } from '@/social/api';

import { feedMark, feedNews, progressMark, progressNews, standingMark, standingNews } from './news';

describe('the feed', () => {
  const post = (id: string, mine = false) => ({ id, mine }) as Post;

  it('is marked by its newest post', () => {
    expect(feedMark([post('b'), post('c'), post('a')])).toBe('c');
    expect(feedMark([])).toBeUndefined();
  });

  it('has news when somebody else posted since', () => {
    expect(feedNews('b', [post('c'), post('b')])).toBe(true);
    expect(feedNews('c', [post('c'), post('b')])).toBe(false);
    expect(feedNews('b', [post('c', true), post('b')])).toBe(false);
    expect(feedNews(null, [post('a')])).toBe(true);
    expect(feedNews(null, [])).toBe(false);
  });
});

describe('progress', () => {
  const at = (level: number, tier: number, achievedAt?: string) =>
    progressMark({
      progression: { level, totalLevel: level * 4 } as never,
      badges: [{ tier } as Badge],
      records: achievedAt ? ([{ records: [{ achievedAt }] }] as never) : undefined,
    });

  it('has news when a level, a tier or a record went up', () => {
    const seen = at(4, 1, '2026-12-01T10:00:00Z');
    expect(progressNews(seen, at(4, 1, '2026-12-01T10:00:00.000Z'))).toBe(false);
    expect(progressNews(seen, at(5, 1, '2026-12-01T10:00:00Z'))).toBe(true);
    expect(progressNews(seen, at(4, 2, '2026-12-01T10:00:00Z'))).toBe(true);
    expect(progressNews(seen, at(4, 1, '2026-12-02T10:00:00Z'))).toBe(true);
  });

  it('has none when something went down, has not arrived, or was never marked', () => {
    expect(progressNews(at(4, 1), at(3, 0))).toBe(false);
    expect(progressNews(at(4, 1, '2026-12-01T10:00:00Z'), at(4, 1))).toBe(false);
    expect(progressNews(null, at(9, 9))).toBe(false);
  });
});

describe('the account standing', () => {
  const sanction = (overrides: Partial<Sanction> = {}) => ({ id: 'one', ...overrides }) as Sanction;

  it('has news for every decision until it was read', () => {
    const imposed = standingMark([sanction()]);
    expect(standingNews(null, imposed)).toBe(true);
    expect(standingNews(imposed, imposed)).toBe(false);
    expect(standingNews(imposed, standingMark([sanction({ liftedAt: 'now' })]))).toBe(true);
    expect(standingNews(imposed, standingMark([sanction({ id: 'two' }), sanction()]))).toBe(true);
    expect(standingNews(null, standingMark([]))).toBe(false);
  });

  it('does not call the player\'s own appeal news, but the answer to it', () => {
    const imposed = standingMark([sanction()]);
    const appeal = { text: 'Please', submittedAt: 'now', status: 'OPEN' as const };
    expect(standingNews(imposed, standingMark([sanction({ appeal })]))).toBe(false);
    expect(
      standingNews(imposed, standingMark([sanction({ appeal: { ...appeal, status: 'REFUSED' } })]))
    ).toBe(true);
  });
});
