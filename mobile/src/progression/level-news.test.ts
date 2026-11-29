import { levelNews, reachedRank } from './level-news';

describe('levelNews', () => {
  it('starts quietly on a phone that has never shown a level', () => {
    expect(levelNews(undefined, 1)).toEqual({ shown: 1 });
    expect(levelNews(undefined, 37)).toEqual({ shown: 37 });
  });

  it('celebrates a level above the one last shown, and keeps it news until it is seen', () => {
    expect(levelNews(4, 5)).toEqual({ celebrate: 5, shown: 4 });
  });

  it('celebrates once, with the last level, when several were crossed', () => {
    expect(levelNews(1, 5)).toEqual({ celebrate: 5, shown: 1 });
  });

  it('says nothing while the level stays the same', () => {
    expect(levelNews(5, 5)).toEqual({ shown: 5 });
  });

  it('follows the level down, so reaching it again is news again', () => {
    const afterDelete = levelNews(5, 4);
    expect(afterDelete).toEqual({ shown: 4 });
    expect(levelNews(afterDelete.shown, 5)).toEqual({ celebrate: 5, shown: 4 });
  });
});

describe('reachedRank', () => {
  const bronze = { id: 'bronze', name: 'Bronze', level: 10 };

  it('is news when the rank begins above the level last shown', () => {
    expect(reachedRank(9, bronze)).toBe(bronze);
    expect(reachedRank(4, bronze)).toBe(bronze);
  });

  it('is not news for a level inside a rank the player was in already', () => {
    expect(reachedRank(10, bronze)).toBeUndefined();
    expect(reachedRank(14, bronze)).toBeUndefined();
  });
});
