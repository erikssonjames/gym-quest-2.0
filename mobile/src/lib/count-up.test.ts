import { countUpValue } from './count-up';

describe('countUpValue', () => {
  it('starts at zero and ends on the target', () => {
    expect(countUpValue(400, 0, 800)).toBe(0);
    expect(countUpValue(400, 800, 800)).toBe(400);
    expect(countUpValue(400, 5000, 800)).toBe(400);
  });

  it('never runs backwards or past the target', () => {
    let previous = 0;
    for (let elapsed = 0; elapsed <= 800; elapsed += 16) {
      const value = countUpValue(2250, elapsed, 800);
      expect(value).toBeGreaterThanOrEqual(previous);
      expect(value).toBeLessThanOrEqual(2250);
      previous = value;
    }
  });

  it('covers most of the distance in the first half', () => {
    expect(countUpValue(400, 400, 800)).toBe(350);
  });

  it('shows the target at once when there is no time to count in', () => {
    expect(countUpValue(400, 0, 0)).toBe(400);
    expect(countUpValue(400, -50, 800)).toBe(0);
  });
});
