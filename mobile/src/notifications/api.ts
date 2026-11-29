import { useInfiniteQuery, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';

/**
 * What the app asks the backend about notifications: the list of what the player was told, how
 * much of it is unread, and which of it is pushed to the phone. The list is the record. A push is
 * the same sentence on the lock screen, and is the phone's own business (`push.ts`).
 */

export type Notification = components['schemas']['Notification'];
export type NotificationSettings = components['schemas']['NotificationSettings'];

const NOTIFICATIONS = ['notifications'] as const;
const LIST = [...NOTIFICATIONS, 'list'] as const;
const UNREAD = [...NOTIFICATIONS, 'unread'] as const;
const SETTINGS = [...NOTIFICATIONS, 'settings'] as const;

/** How often the count of unread notifications is asked for while the app is open. */
const UNREAD_EVERY_MS = 60_000;

/** The player's notifications, newest first, a stretch at a time. */
export function useNotifications() {
  return useInfiniteQuery({
    queryKey: LIST,
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET('/api/v1/notifications', {
          params: { query: pageParam ? { before: pageParam } : {} },
        })
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.next,
  });
}

/** How many notifications the player has not read. Kept up to date while the app is open. */
export function useUnreadNotifications(): number {
  const unread = useQuery({
    queryKey: UNREAD,
    queryFn: async () => unwrap(await api.GET('/api/v1/notifications/unread')),
    refetchInterval: UNREAD_EVERY_MS,
  });
  return unread.data?.unread ?? 0;
}

/** Says that the player has seen everything up to this notification. */
export async function markNotificationsRead(upTo: string): Promise<void> {
  const left = unwrap(await api.PUT('/api/v1/notifications/read', { body: { upTo } }));
  queryClient.setQueryData(UNREAD, left);
}

/** Asks for the list and the count again, after a push said that there is something new. */
export function refreshNotifications(): Promise<void> {
  return queryClient.invalidateQueries({ queryKey: NOTIFICATIONS });
}

/** Which groups of notifications are pushed to the player's phones. */
export function useNotificationSettings() {
  return useQuery({
    queryKey: SETTINGS,
    queryFn: async () => unwrap(await api.GET('/api/v1/notifications/settings')),
  });
}

export async function updateNotificationSettings(settings: NotificationSettings): Promise<void> {
  queryClient.setQueryData(
    SETTINGS,
    unwrap(await api.PUT('/api/v1/notifications/settings', { body: settings }))
  );
}

/** Tells the backend which phone pushes go to, under the name the phone gave itself. */
export async function registerPushDevice(
  deviceId: string,
  token: string,
  platform: 'IOS' | 'ANDROID'
): Promise<void> {
  unwrap(
    await api.PUT('/api/v1/notifications/devices/{deviceId}', {
      params: { path: { deviceId } },
      body: { token, platform },
    })
  );
}

/** Takes this phone off the player's list, before it signs out. */
export async function removePushDevice(deviceId: string): Promise<void> {
  unwrap(
    await api.DELETE('/api/v1/notifications/devices/{deviceId}', { params: { path: { deviceId } } })
  );
}
