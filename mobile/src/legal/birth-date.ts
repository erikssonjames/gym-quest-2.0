/**
 * The date of birth a person types when they sign up, as three numbers. It is sent to the backend,
 * which checks it against the minimum age and does not keep it; the app does not keep it either,
 * beyond the screens that ask for it.
 */
export type BirthDateParts = { day: string; month: string; year: string };

export const NO_BIRTH_DATE: BirthDateParts = { day: '', month: '', year: '' };

/** The date as the backend takes it, `1990-05-17`, or undefined when the three are not a date. */
export function toIsoDate(parts: BirthDateParts): string | undefined {
  if (!/^\d{1,2}$/.test(parts.day.trim()) || !/^\d{1,2}$/.test(parts.month.trim())) {
    return undefined;
  }
  if (!/^\d{4}$/.test(parts.year.trim())) {
    return undefined;
  }
  const day = Number(parts.day);
  const month = Number(parts.month);
  const year = Number(parts.year);
  const date = new Date(Date.UTC(year, month - 1, day));
  // The 31st of a month of 30 days rolls over into the next one, and is not a date.
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) {
    return undefined;
  }
  return `${parts.year.trim()}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

/** How many birthdays somebody born on `isoDate` has had by `today`, by the phone's calendar. */
export function ageOn(isoDate: string, today: Date = new Date()): number {
  const [year, month, day] = isoDate.split('-').map(Number);
  const hadBirthdayThisYear =
    today.getMonth() + 1 > month || (today.getMonth() + 1 === month && today.getDate() >= day);
  return today.getFullYear() - year - (hadBirthdayThisYear ? 0 : 1);
}

/**
 * The message to show under the date, or undefined when it is a date of somebody old enough. The
 * backend checks the same and has the last word; asking here first spares somebody too young the
 * wait for an email.
 */
export function validateBirthDate(
  parts: BirthDateParts,
  minimumAge: number,
  today: Date = new Date()
): string | undefined {
  const iso = toIsoDate(parts);
  if (!iso || ageOn(iso, today) < 0 || ageOn(iso, today) > 120) {
    return 'Enter your date of birth';
  }
  return ageOn(iso, today) < minimumAge ? tooYoung(minimumAge) : undefined;
}

export function tooYoung(minimumAge: number): string {
  return `You have to be ${minimumAge} or older to have a HeroWeight account.`;
}
