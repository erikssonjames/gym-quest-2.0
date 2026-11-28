import * as Crypto from 'expo-crypto';

/**
 * An id for something created on this phone (a workout, a set, a plan): a UUIDv7, the same format
 * the backend uses, so ids sort by when they were made. The phone can name a record before the
 * backend has seen it, which is what makes logging offline and repeating a request safe.
 */
export function newId(now: number = Date.now()): string {
  const bytes = Crypto.getRandomBytes(16);

  // 48 bits of time, then the version, then random bits around the 2-bit variant.
  bytes[0] = Math.floor(now / 2 ** 40) & 0xff;
  bytes[1] = Math.floor(now / 2 ** 32) & 0xff;
  bytes[2] = Math.floor(now / 2 ** 24) & 0xff;
  bytes[3] = Math.floor(now / 2 ** 16) & 0xff;
  bytes[4] = Math.floor(now / 2 ** 8) & 0xff;
  bytes[5] = now & 0xff;
  bytes[6] = 0x70 | (bytes[6] & 0x0f);
  bytes[8] = 0x80 | (bytes[8] & 0x3f);

  const hex = Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}
