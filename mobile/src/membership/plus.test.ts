import { AI_WORKOUTS, extendedBy, includes, membershipLine, tierName } from './plus';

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

describe('includes', () => {
  it('gives each tier what the smaller ones have', () => {
    const plus = { shown: true, active: true, tier: 'PLUS' } as const;
    expect(includes(plus, 'LITE')).toBe(true);
    expect(includes(plus, 'PLUS')).toBe(true);
    expect(includes(plus, 'MAX')).toBe(false);
  });

  it('gives nothing once it has ended, or without it', () => {
    expect(includes({ shown: true, active: false, tier: 'MAX' }, 'LITE')).toBe(false);
    expect(includes({ shown: true, active: false }, 'LITE')).toBe(false);
  });
});

describe('tierName', () => {
  it('names each, and is plain Plus for an answer from before there were tiers', () => {
    expect(tierName('LITE')).toBe('Plus Lite');
    expect(tierName('MAX')).toBe('Plus Max');
    expect(tierName(undefined)).toBe('Plus');
  });
});

describe('the number of workouts built with AI', () => {
  // The app has no types for Node, which only its tests run in. They run in `mobile/`.
  const files = jest.requireActual<{ readFileSync(path: string, encoding: string): string }>('fs');
  const read = (path: string) => files.readFileSync(`../${path}`, 'utf8');

  it('is what the backend counts', () => {
    const settings = read('backend/src/main/resources/application.yaml');
    expect(settings).toContain(`plus-drafts: ${AI_WORKOUTS.PLUS}\n`);
    expect(settings).toContain(`max-drafts: ${AI_WORKOUTS.MAX}\n`);
    expect(settings).toContain('member-window: 30d\n');
  });

  it('is what the landing page says', () => {
    const page = read('site/src/index.html');
    expect(page).toContain(`<li>${AI_WORKOUTS.PLUS} workouts built with AI every 30 days</li>`);
    expect(page).toContain(`<li>${AI_WORKOUTS.MAX} workouts built with AI every 30 days</li>`);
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
