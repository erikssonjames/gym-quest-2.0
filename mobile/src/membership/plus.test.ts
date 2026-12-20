import {
  AI_WORKOUTS,
  extendedBy,
  featuresOf,
  FREE_CHART_DAYS,
  includes,
  membershipLine,
  OFFERED,
  tierName,
  tiersShownTo,
} from './plus';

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

// The app has no types for Node, which only its tests run in. They run in `mobile/`.
const files = jest.requireActual<{ readFileSync(path: string, encoding: string): string }>('fs');
const read = (path: string) => files.readFileSync(`../${path}`, 'utf8');

describe('featuresOf', () => {
  it('has what the smaller tiers have, and says from where', () => {
    const plus = featuresOf('PLUS');
    expect(plus.map((feature) => feature.title)).toEqual([
      'Charts of all time',
      'Training analysis',
      'Weeks compared',
      'Supporter avatars',
      '15 workouts built with AI',
      'Level card styles',
    ]);
    expect(plus.map((feature) => feature.from)).toEqual([
      'LITE',
      'LITE',
      'LITE',
      'LITE',
      'PLUS',
      'PLUS',
    ]);
  });

  it('names only one number of workouts for the tier with the most', () => {
    expect(featuresOf('MAX').map((feature) => feature.title)).toEqual([
      'Charts of all time',
      'Training analysis',
      'Weeks compared',
      'Supporter avatars',
      '30 workouts built with AI',
      'Level card styles',
    ]);
  });
});

describe('tiersShownTo', () => {
  const names = (tier?: 'LITE' | 'PLUS' | 'MAX', active = true) =>
    tiersShownTo({ shown: true, active: active && tier !== undefined, tier }).map((one) => one.name);

  it('is Plus for somebody without it, also when they had another tier', () => {
    expect(names()).toEqual(['Plus']);
    expect(names('MAX', false)).toEqual(['Plus']);
  });

  it('is also what somebody was given, and nothing smaller than that', () => {
    expect(names('LITE')).toEqual(['Plus Lite', 'Plus']);
    expect(names('PLUS')).toEqual(['Plus']);
    expect(names('MAX')).toEqual(['Plus Max']);
  });
});

describe('the number of workouts built with AI', () => {
  it('is what the backend counts', () => {
    const settings = read('backend/src/main/resources/application.yaml');
    expect(settings).toContain(`free-drafts: ${AI_WORKOUTS.FREE}\n`);
    expect(settings).toContain(`plus-drafts: ${AI_WORKOUTS.PLUS}\n`);
    expect(settings).toContain(`max-drafts: ${AI_WORKOUTS.MAX}\n`);
    expect(settings).toContain('member-window: 30d\n');
  });

  it('is what the landing page says', () => {
    const page = read('site/src/index.html');
    expect(page).toContain(`<li>${AI_WORKOUTS.PLUS} workouts built with AI every 30 days</li>`);
    expect(page).toContain(`<li>${AI_WORKOUTS.FREE} workouts built with AI, to try it</li>`);
  });
});

describe('how far the free charts go', () => {
  it('is where the backend cuts them off, and what the landing page says', () => {
    const rules = JSON.parse(read('backend/src/test/resources/records/rules.json'));
    expect(FREE_CHART_DAYS).toBe(rules.analysis.freeDays);
    expect(read('site/src/index.html')).toContain(`Charts of the last ${FREE_CHART_DAYS} days`);
  });
});

describe('what is on offer', () => {
  it('is Plus alone, here and on the landing page', () => {
    expect(tierName(OFFERED)).toBe('Plus');
    const page = read('site/src/index.html');
    expect(page).toContain('<h3>Plus</h3>');
    expect(page).not.toMatch(/Plus Lite|Plus Max/);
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
