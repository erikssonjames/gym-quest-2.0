import { useMutation, useQuery } from '@tanstack/react-query';
import * as Device from 'expo-device';
import { Platform } from 'react-native';

import { api } from '@/api/client';
import { toApiError } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';

import { endSession, getSession, startSession, useSession } from './session';

export type Me = components['schemas']['Me'];
export type AuthResponse = components['schemas']['AuthResponse'];
export type DeviceSession = components['schemas']['Session'];

const ME = ['me'] as const;
const SESSIONS = ['me', 'sessions'] as const;

/** How this device appears in the user's list of signed-in devices. */
const deviceName = Device.modelName ?? (Platform.OS === 'web' ? 'Web browser' : undefined);

/** Returns the body of a successful call, or throws the backend's problem as an ApiError. */
function unwrap<T>(result: { data?: T; error?: unknown; response: Response }): T {
  if (!result.response.ok) {
    throw toApiError(result.error, result.response);
  }
  return result.data as T;
}

/** Stores the tokens of a successful sign-in and remembers who signed in. */
async function signedIn(auth: AuthResponse): Promise<AuthResponse> {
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

export function useSignUp() {
  return useMutation({
    mutationFn: async (input: { email: string; password: string }) =>
      signedIn(unwrap(await api.POST('/api/v1/auth/register', { body: { ...input, deviceName } }))),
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
    mutationFn: async (input: { username?: string; displayName?: string }) =>
      unwrap(await api.PATCH('/api/v1/me', { body: input })),
    onSuccess: (me) => queryClient.setQueryData(ME, me),
  });
}

export function useSendEmailVerification() {
  return useMutation({
    mutationFn: async () => unwrap(await api.POST('/api/v1/me/email-verification')),
  });
}

export function useConfirmEmail() {
  return useMutation({
    mutationFn: async (input: { code: string }) =>
      unwrap(await api.POST('/api/v1/me/email-verification/confirm', { body: input })),
    onSuccess: (me) => queryClient.setQueryData(ME, me),
  });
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
