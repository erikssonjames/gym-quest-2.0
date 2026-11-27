import { compareVersions, isAppSupported } from './version';

describe('compareVersions', () => {
  it('orders by major, then minor, then patch', () => {
    expect(compareVersions('1.0.0', '2.0.0')).toBeLessThan(0);
    expect(compareVersions('1.10.0', '1.9.0')).toBeGreaterThan(0);
    expect(compareVersions('1.2.3', '1.2.3')).toBe(0);
  });

  it('treats missing parts as zero and ignores suffixes', () => {
    expect(compareVersions('1.2', '1.2.0')).toBe(0);
    expect(compareVersions('1.2.0+abc1234', '1.2.0')).toBe(0);
    expect(compareVersions('1.3.0-beta', '1.2.9')).toBeGreaterThan(0);
  });
});

describe('isAppSupported', () => {
  it('accepts the minimum version and anything newer', () => {
    expect(isAppSupported('0.1.0', '0.1.0')).toBe(true);
    expect(isAppSupported('0.2.0', '0.1.0')).toBe(true);
  });

  it('rejects an app older than the minimum', () => {
    expect(isAppSupported('0.1.0', '0.2.0')).toBe(false);
  });
});
