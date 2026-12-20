import { pressEquipment, problemOf, triesLine } from './labels';

describe('triesLine', () => {
  it('counts the free tries', () => {
    expect(triesLine({ renews: false, triesLeft: 3 })).toBe('3 free tries left');
    expect(triesLine({ renews: false, triesLeft: 1 })).toBe('1 free try left');
    expect(triesLine({ renews: false, triesLeft: 0 })).toBe('Your free tries are used');
  });

  it('counts those of Plus in their thirty days, and says when there is one again', () => {
    expect(triesLine({ renews: true, triesLeft: 30 })).toBe('30 workouts left in these 30 days');
    expect(triesLine({ renews: true, triesLeft: 1 })).toBe('1 workout left in these 30 days');
    expect(triesLine({ renews: true, triesLeft: 0, nextTryAt: '2027-01-05T12:00:00Z' })).toMatch(
      /^None left\. The next one is on .*2027/
    );
  });
});

describe('pressEquipment', () => {
  it('puts a choice on and off', () => {
    expect(pressEquipment(['BARBELL'], 'CABLE')).toEqual(['BARBELL', 'CABLE']);
    expect(pressEquipment(['BARBELL', 'CABLE'], 'BARBELL')).toEqual(['CABLE']);
  });

  it('has no equipment go with nothing else', () => {
    expect(pressEquipment(['BARBELL', 'CABLE'], 'NONE')).toEqual(['NONE']);
    expect(pressEquipment(['NONE'], 'DUMBBELL')).toEqual(['DUMBBELL']);
    expect(pressEquipment(['NONE'], 'NONE')).toEqual([]);
  });
});

describe('problemOf', () => {
  it('tells a refusal from no answer, and that neither cost a try', () => {
    expect(problemOf({ problem: 'DECLINED' }).line).toMatch(/another way.*no try/);
    expect(problemOf({ problem: 'NO_ANSWER' }).line).toMatch(/Try again.*no try/);
    expect(problemOf({}).title).toBe('The AI did not answer');
  });
});
