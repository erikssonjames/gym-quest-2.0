/**
 * Push in the browser: there is none. The browser build shows the list of notifications and keeps
 * its count up to date while it is open, which is all it can do. See `push.ts` for the phone.
 */

export function startPush(): () => void {
  return () => undefined;
}

export async function stopPushOnThisPhone(): Promise<void> {
  // No phone, nothing registered.
}
