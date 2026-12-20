import { useMutation, useQuery } from '@tanstack/react-query';
import * as Device from 'expo-device';
import { useEffect } from 'react';
import { Platform } from 'react-native';

import { api } from '@/api/client';
import { ApiError, unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';
import type { PickedPicture } from '@/media/pick';
import { stopPushOnThisPhone } from '@/notifications/push';
import { QUESTS } from '@/quests/keys';
import { LEADERBOARDS } from '@/records/keys';
import { SOCIAL } from '@/social/keys';

import { endSession, getSession, startSession, useSession } from './session';

export type Me = components['schemas']['Me'];
export type AuthResponse = components['schemas']['AuthResponse'];
export type DeviceSession = components['schemas']['Session'];

const ME = ['me'] as const;
const SESSIONS = ['me', 'sessions'] as const;

/** How this device appears in the user's list of signed-in devices. */
const deviceName = Device.modelName ?? (Platform.OS === 'web' ? 'Web browser' : undefined);

/** Stores the tokens of a successful sign-in and remembers who signed in. */
async function signedIn(auth: AuthResponse): Promise<AuthResponse> {
  // Whatever the cache still holds belongs to whoever used this device before.
  queryClient.removeQueries();
  queryClient.setQueryData(ME, auth.user);
  await startSession(
    {
      accessToken: auth.accessToken,
      accessTokenExpiresAt: auth.accessTokenExpiresAt,
      refreshToken: auth.refreshToken,
    },
    auth.accountRestored
  );
  return auth;
}

// A sign-up under way: what the first screen collected, kept for the second. In memory only, so
// neither the address nor the password ends up in a URL or on disk.
// The date of birth is among them: the backend checks it again with the code and keeps it no
// longer than that, and neither does the phone.
type SignUp = { email: string; password: string; birthDate: string; termsVersion: string };
let pendingSignUp: SignUp | null = null;

/** The address a sign-up code was sent to, or null when no sign-up is under way. */
export function pendingSignUpEmail(): string | null {
  return pendingSignUp?.email ?? null;
}

async function requestSignUpCode(email: string, birthDate: string): Promise<void> {
  unwrap(await api.POST('/api/v1/auth/sign-up', { body: { email, birthDate } }));
}

/**
 * First step of signing up: has a code emailed to the address. No account exists yet; the password
 * is only sent along with that code, in {@link useConfirmSignUp}.
 */
export function useRequestSignUp() {
  return useMutation({
    mutationFn: async (input: SignUp) => {
      try {
        await requestSignUpCode(input.email, input.birthDate);
      } catch (error) {
        // A code went out moments ago and still works, so the next screen is the right place to be.
        if (!(error instanceof ApiError && error.code === 'code_sent_recently')) {
          throw error;
        }
      }
      pendingSignUp = input;
    },
  });
}

export function useResendSignUpCode() {
  return useMutation({
    mutationFn: async () => {
      if (pendingSignUp) {
        await requestSignUpCode(pendingSignUp.email, pendingSignUp.birthDate);
      }
    },
  });
}

/** Second step of signing up: the emailed code creates the account and signs in. */
export function useConfirmSignUp() {
  return useMutation({
    mutationFn: async (input: { code: string }) => {
      if (!pendingSignUp) {
        throw new Error('Start again from the sign-up screen.');
      }
      const auth = unwrap(
        await api.POST('/api/v1/auth/sign-up/confirm', {
          body: { ...pendingSignUp, code: input.code, deviceName },
        })
      );
      pendingSignUp = null;
      return signedIn(auth);
    },
  });
}

export function useSignIn() {
  return useMutation({
    mutationFn: async (input: { email: string; password: string }) =>
      signedIn(unwrap(await api.POST('/api/v1/auth/login', { body: { ...input, deviceName } }))),
  });
}

/**
 * Signs this device out. The backend is told so the session ends there too, but the device signs
 * out even if that message does not get through.
 */
export async function signOut(): Promise<void> {
  const session = getSession();
  if (session.status === 'signedIn') {
    const { refreshToken } = session.tokens;
    // While the token still works: the phone takes itself off the list pushes go to.
    await stopPushOnThisPhone();
    api.POST('/api/v1/auth/logout', { body: { refreshToken } }).catch(() => undefined);
  }
  await endSession();
  queryClient.clear();
}

// The address a reset code was just requested for. Handed to the next screen from here, in memory,
// so that it never appears in a URL.
let passwordResetEmail = '';

export function useRequestPasswordReset() {
  return useMutation({
    mutationFn: async (input: { email: string }) => {
      unwrap(await api.POST('/api/v1/auth/password-reset', { body: input }));
      passwordResetEmail = input.email;
    },
  });
}

/** The address the last reset code was requested for, or an empty string. */
export function requestedPasswordResetEmail(): string {
  return passwordResetEmail;
}

export function useConfirmPasswordReset() {
  return useMutation({
    mutationFn: async (input: { email: string; code: string; newPassword: string }) =>
      unwrap(await api.POST('/api/v1/auth/password-reset/confirm', { body: input })),
  });
}

/** The signed-in user's account. */
export function useMe() {
  const session = useSession();
  return useQuery({
    queryKey: ME,
    queryFn: async () => unwrap(await api.GET('/api/v1/me')),
    enabled: session.status === 'signedIn',
    staleTime: 60_000,
  });
}

export function useUpdateProfile() {
  return useMutation({
    mutationFn: async (input: {
      username?: string;
      displayName?: string;
      timeZone?: string;
      avatar?: string;
      cardStyle?: string;
    }) =>
      unwrap(await api.PATCH('/api/v1/me', { body: input })),
    onSuccess: faceChanged,
  });
}

/** Takes in the account as it is now, and has every screen that shows the player ask again. */
function faceChanged(me: Me): void {
  queryClient.setQueryData(ME, me);
  queryClient.invalidateQueries({ queryKey: SOCIAL });
  queryClient.invalidateQueries({ queryKey: LEADERBOARDS });
}

/** Shows the player by a photo of their own, in place of the avatar or the picture before it. */
export function useSetPicture() {
  return useMutation({
    mutationFn: async (picture: PickedPicture) =>
      unwrap(
        await api.PUT('/api/v1/me/picture', {
          headers: { 'Content-Type': picture.contentType },
          // The types know a file as a string. It goes out as the bytes it is.
          body: picture.body as unknown as string,
          bodySerializer: (body) => body as unknown as BodyInit,
        })
      ),
    onSuccess: faceChanged,
  });
}

/** Takes the player's picture down. They are shown by their avatar again. */
export function useRemovePicture() {
  return useMutation({
    mutationFn: async () => unwrap(await api.DELETE('/api/v1/me/picture')),
    onSuccess: faceChanged,
  });
}

/** The time zone this phone is set to, as an IANA name, or undefined where it cannot be told. */
export function deviceTimeZone(): string | undefined {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || undefined;
  } catch {
    return undefined;
  }
}

// What the backend was already told in this run, as `user:zone`. A zone it does not know is
// refused, and must not be sent again on every render.
const zonesTold = new Set<string>();

/**
 * Tells the backend the phone's time zone when it is not the one on the account. Quests and the
 * streak count in the player's own days and weeks, and the backend has no other way to know when
 * their midnight is. A phone that travels says so the next time the app opens.
 */
export function useTimeZoneSync(me: Me | undefined): void {
  const zone = deviceTimeZone();
  const userId = me?.id;
  const known = me?.timeZone;
  useEffect(() => {
    if (!userId || !zone || zone === known || zonesTold.has(`${userId}:${zone}`)) {
      return;
    }
    zonesTold.add(`${userId}:${zone}`);
    api
      .PATCH('/api/v1/me', { body: { timeZone: zone } })
      .then(unwrap)
      .then((updated) => {
        queryClient.setQueryData(ME, updated);
        // Today may be another day now.
        return queryClient.invalidateQueries({ queryKey: QUESTS });
      })
      // Not worth interrupting anyone for: the next launch tries again.
      .catch(() => undefined);
  }, [userId, zone, known]);
}

export function useChangePassword() {
  return useMutation({
    mutationFn: async (input: { currentPassword?: string; newPassword: string }) =>
      unwrap(await api.PUT('/api/v1/me/password', { body: input })),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ME }),
        queryClient.invalidateQueries({ queryKey: SESSIONS }),
      ]),
  });
}

/** The devices the user is signed in on. */
export function useDeviceSessions() {
  return useQuery({
    queryKey: SESSIONS,
    queryFn: async () => unwrap(await api.GET('/api/v1/me/sessions')),
  });
}

export function useRevokeDeviceSession() {
  return useMutation({
    mutationFn: async (sessionId: string) =>
      unwrap(
        await api.DELETE('/api/v1/me/sessions/{sessionId}', { params: { path: { sessionId } } })
      ),
    onSettled: () => queryClient.invalidateQueries({ queryKey: SESSIONS }),
  });
}

/** Asks for the account to be deleted. The backend signs every device out; this one follows. */
export function useDeleteAccount() {
  return useMutation({
    mutationFn: async () => {
      unwrap(await api.DELETE('/api/v1/me'));
      await endSession();
      queryClient.clear();
    },
  });
}
