/**
 * Compares dotted numeric versions such as "1.4.0". Returns a negative number when `a` is older
 * than `b`, zero when equal, positive when newer. Suffixes ("-beta", "+abc123") are ignored.
 */
export function compareVersions(a: string, b: string): number {
  const left = parts(a);
  const right = parts(b);
  for (let i = 0; i < Math.max(left.length, right.length); i++) {
    const difference = (left[i] ?? 0) - (right[i] ?? 0);
    if (difference !== 0) {
      return difference;
    }
  }
  return 0;
}

/** Whether this app build is still served by a backend that requires `minAppVersion`. */
export function isAppSupported(appVersion: string, minAppVersion: string): boolean {
  return compareVersions(appVersion, minAppVersion) >= 0;
}

function parts(version: string): number[] {
  return version
    .split(/[-+]/)[0]
    .split('.')
    .map((part) => Number.parseInt(part, 10) || 0);
}
