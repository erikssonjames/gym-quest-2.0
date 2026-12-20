import { extendedBy, membershipLine } from './plus';

const NOW = new Date(2026, 11, 20, 12);

describe('membershipLine', () => {
  it('says until when, with the year', () => {
    const until = new Date(2027, 0, 19, 12).toISOString();
    expect(membershipLine({ shown: true, active: true, until })).toBe('Until 19 Jan 2027');
  });

  it('says when it ended', () => {
    const until = new Date(2026, 11, 18, 12).toISOString();
    expect(membershipLine({ shown: true, active: false, until })).toBe('Ended 18 Dec 2026');
  });

  it('says nothing to somebody who never had it', () => {
    expect(membershipLine({ shown: true, active: false })).toBeUndefined();
  });
});

describe('extendedBy', () => {
  it('counts from now for somebody without Plus, also when they had it once', () => {
    expect(extendedBy(30, { shown: true, active: false }, NOW)).toEqual(new Date(2027, 0, 19, 12));
    const until = new Date(2026, 10, 1, 12).toISOString();
    expect(extendedBy(30, { shown: true, active: false, until }, NOW)).toEqual(
      new Date(2027, 0, 19, 12)
    );
  });

  it('adds to what is left for somebody who has it', () => {
    const until = new Date(2027, 2, 1, 12).toISOString();
    expect(extendedBy(30, { shown: true, active: true, until }, NOW)).toEqual(
      new Date(2027, 2, 31, 12)
    );
  });
});
