import { sameTiers, tierNews, tierShown } from './tier-news';

const badges = (lifter: number, sets: number) => [
  { id: 'frequent-lifter', tier: lifter },
  { id: 'set-collector', tier: sets },
];

describe('tierNews', () => {
  it('starts from what the player holds on a phone that has shown nothing yet', () => {
    expect(tierNews(undefined, badges(2, 1))).toEqual({
      shown: { 'frequent-lifter': 2, 'set-collector': 1 },
    });
  });

  it('has no news while nothing has changed', () => {
    const shown = { 'frequent-lifter': 2, 'set-collector': 1 };

    const news = tierNews(shown, badges(2, 1));

    expect(news.celebrate).toBeUndefined();
    expect(sameTiers(news.shown, shown)).toBe(true);
  });

  it('celebrates a tier that is higher than the one shown, and keeps it news until it was seen', () => {
    const shown = { 'frequent-lifter': 2, 'set-collector': 1 };

    const news = tierNews(shown, badges(3, 1));

    expect(news.celebrate).toBe('frequent-lifter');
    expect(news.shown).toEqual(shown);
    // Seen: the next look has no news.
    const after = tierShown(news.shown, { id: 'frequent-lifter', tier: 3 });
    expect(tierNews(after, badges(3, 1)).celebrate).toBeUndefined();
  });

  it('tells of one badge at a time, in the order they are listed', () => {
    const shown = { 'frequent-lifter': 2, 'set-collector': 1 };

    const first = tierNews(shown, badges(3, 2));
    expect(first.celebrate).toBe('frequent-lifter');

    const second = tierNews(tierShown(first.shown, { id: 'frequent-lifter', tier: 3 }), badges(3, 2));
    expect(second.celebrate).toBe('set-collector');
  });

  it('forgets a tier that was lost, so that reaching it again is news again', () => {
    const lost = tierNews({ 'frequent-lifter': 2, 'set-collector': 1 }, badges(1, 1));
    expect(lost.celebrate).toBeUndefined();
    expect(lost.shown['frequent-lifter']).toBe(1);

    expect(tierNews(lost.shown, badges(2, 1)).celebrate).toBe('frequent-lifter');
  });

  it('takes a badge this phone has never seen as one that was at no tier', () => {
    const news = tierNews({ 'frequent-lifter': 2 }, badges(2, 1));

    expect(news.celebrate).toBe('set-collector');
    expect(tierNews({ 'frequent-lifter': 2 }, badges(2, 0)).celebrate).toBeUndefined();
  });
});
