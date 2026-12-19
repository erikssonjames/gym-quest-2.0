import AsyncStorage from '@react-native-async-storage/async-storage';
import Constants from 'expo-constants';
import * as Device from 'expo-device';
import * as Notifications from 'expo-notifications';
import { AndroidImportance } from 'expo-notifications';
import { router } from 'expo-router';
import { Platform } from 'react-native';

import { newId } from '@/lib/ids';

import { refreshNotifications, registerPushDevice, removePushDevice } from './api';
import { notificationHref } from './labels';

/**
 * Push on a phone. The phone asks whether it may show notifications, gets a token from Expo and
 * tells the backend, under a name it gives itself once and keeps. A push that arrives while the
 * app is open is shown as a banner and has the list asked for again; a push that is tapped opens
 * the screen it is about.
 *
 * None of this happens in a simulator, or in a build without an EAS project: there is no token to
 * be had there, and the list in the app works without one. The browser has `push.web.ts`.
 */

/** Where the phone keeps the name it gave itself. It outlives a sign-out, not a reinstall. */
const DEVICE_KEY = 'heroweight.push-device';

/** The channel Android shows pushes in. The backend sends every push to it by this name. */
const CHANNEL = 'default';

Notifications.setNotificationHandler({
  handleNotification: async () => ({
    shouldShowBanner: true,
    shouldShowList: true,
    shouldPlaySound: false,
    shouldSetBadge: false,
  }),
});

async function deviceId(): Promise<string> {
  const known = await AsyncStorage.getItem(DEVICE_KEY);
  if (known) {
    return known;
  }
  const id = newId();
  await AsyncStorage.setItem(DEVICE_KEY, id);
  return id;
}

/** Asks for permission and a token, and tells the backend. Whatever fails here, the app goes on without push. */
async function register(): Promise<void> {
  const projectId: string | undefined =
    Constants.expoConfig?.extra?.eas?.projectId ?? Constants.easConfig?.projectId;
  if (!Device.isDevice || !projectId) {
    return;
  }
  if (Platform.OS === 'android') {
    // Android only asks the player once there is a channel to ask about.
    await Notifications.setNotificationChannelAsync(CHANNEL, {
      name: 'HeroWeight',
      importance: AndroidImportance.DEFAULT,
    });
  }
  let permission = await Notifications.getPermissionsAsync();
  if (!permission.granted && permission.canAskAgain) {
    permission = await Notifications.requestPermissionsAsync();
  }
  if (!permission.granted) {
    return;
  }
  const token = (await Notifications.getExpoPushTokenAsync({ projectId })).data;
  await registerPushDevice(await deviceId(), token, Platform.OS === 'ios' ? 'IOS' : 'ANDROID');
}

/** Opens the screen a push is about, from what the backend sent along with it. */
function open(response: Notifications.NotificationResponse): void {
  const data = response.notification.request.content.data ?? {};
  const href = notificationHref(
    typeof data.target === 'string' ? data.target : '',
    typeof data.targetId === 'string' ? data.targetId : undefined
  );
  if (href) {
    router.push(href);
  }
}

/**
 * Starts push for the player who is signed in on this phone: registers the phone, and listens for
 * pushes for as long as they stay signed in. Returns what stops the listening.
 */
export function startPush(): () => void {
  register().catch(() => undefined);
  // The push that opened the app, if one did.
  const opened = Notifications.getLastNotificationResponse();
  if (opened) {
    Notifications.clearLastNotificationResponse();
    open(opened);
  }
  const received = Notifications.addNotificationReceivedListener(() => {
    void refreshNotifications();
  });
  const tapped = Notifications.addNotificationResponseReceivedListener(open);
  return () => {
    received.remove();
    tapped.remove();
  };
}

/**
 * Takes this phone off the player's list, before it signs out. The backend also stops pushing to
 * a phone whose sign-in has ended, so a message that does not get through loses nothing.
 */
export async function stopPushOnThisPhone(): Promise<void> {
  const known = await AsyncStorage.getItem(DEVICE_KEY);
  if (known) {
    await removePushDevice(known).catch(() => undefined);
  }
}
