import { levelNews } from './level-news';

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
