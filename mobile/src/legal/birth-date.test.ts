import { ageOn, toIsoDate, validateBirthDate } from './birth-date';

const TODAY = new Date(2026, 11, 1); // 1 December 2026

describe('toIsoDate', () => {
  it('writes a date the way the backend takes it', () => {
    expect(toIsoDate({ day: '7', month: '3', year: '1994' })).toBe('1994-03-07');
    expect(toIsoDate({ day: '17', month: '05', year: '1990' })).toBe('1990-05-17');
  });

  it('refuses what is not a date', () => {
    expect(toIsoDate({ day: '31', month: '4', year: '1990' })).toBeUndefined();
    expect(toIsoDate({ day: '29', month: '2', year: '2001' })).toBeUndefined();
    expect(toIsoDate({ day: '1', month: '13', year: '1990' })).toBeUndefined();
    expect(toIsoDate({ day: '1', month: '1', year: '90' })).toBeUndefined();
    expect(toIsoDate({ day: '', month: '', year: '' })).toBeUndefined();
    expect(toIsoDate({ day: 'x', month: '1', year: '1990' })).toBeUndefined();
  });

  it('knows a leap day', () => {
    expect(toIsoDate({ day: '29', month: '2', year: '2004' })).toBe('2004-02-29');
  });
});

describe('ageOn', () => {
  it('counts a birthday from the day itself', () => {
    expect(ageOn('2010-12-01', TODAY)).toBe(16);
    expect(ageOn('2010-12-02', TODAY)).toBe(15);
    expect(ageOn('2010-11-30', TODAY)).toBe(16);
  });
});

describe('validateBirthDate', () => {
  it('lets somebody old enough through', () => {
    expect(validateBirthDate({ day: '1', month: '12', year: '2010' }, 16, TODAY)).toBeUndefined();
  });

  it('tells somebody too young so', () => {
    expect(validateBirthDate({ day: '2', month: '12', year: '2010' }, 16, TODAY)).toBe(
      'You have to be 16 or older to have a HeroWeight account.'
    );
  });

  it('asks again for a date that cannot be right', () => {
    expect(validateBirthDate({ day: '', month: '', year: '' }, 16, TODAY)).toBe('Enter your date of birth');
    expect(validateBirthDate({ day: '1', month: '1', year: '2030' }, 16, TODAY)).toBe('Enter your date of birth');
    expect(validateBirthDate({ day: '1', month: '1', year: '1850' }, 16, TODAY)).toBe('Enter your date of birth');
  });
});
