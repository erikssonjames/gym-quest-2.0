import { Stack } from 'expo-router';
import { useEffect } from 'react';
import { View } from 'react-native';

import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { signOut, useMe, useTimeZoneSync } from '@/auth/api';
import { identifyReporter } from '@/lib/reporting';
import { isAppSupported } from '@/lib/version';
import { startVideoDrafts } from '@/media/video-drafts';
import { BannedScreen } from '@/moderation/banned-screen';
import { startPush } from '@/notifications/push';
import { LevelUpWatcher } from '@/progression/level-up';
import { startTrainingSync } from '@/training/sync';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * The signed-in part of the app: the tabs, and the screens that open over them. It needs the
 * user's account before it can show anything. An account that has not said how old its owner is
 * or agreed to the terms in force does that first, and one without a username is sent to pick
 * one. A build the backend no longer supports gets no further than being told to update,
 * and a banned account no further than why it is banned.
 */
export default function AppLayout() {
  const me = useMe();
  const meta = useMeta();

  // The workouts this user left on the phone are loaded, and kept in step with the backend, for as
  // long as they are signed in.
  const userId = me.data?.id;
  useEffect(() => (userId ? startTrainingSync(userId) : undefined), [userId]);
  // So are the videos they picked as proof of something and have not handed in yet.
  useEffect(() => (userId ? startVideoDrafts(userId) : undefined), [userId]);
  // A phone is told what happens while the app is closed. A banned account is told in the app.
  const pushed = userId !== undefined && me.data?.banned === false && Boolean(me.data.username);
  useEffect(() => (pushed ? startPush() : undefined), [pushed, userId]);
  // A crash report says whose it is, by the account's id. It is not taken back when this layout
  // goes: a screen that fails to draw takes the layout with it before the report is written.
  useEffect(() => {
    if (userId) {
      identifyReporter(userId);
    }
  }, [userId]);
  // Quests count in the player's own days, so the backend is told where the phone is.
  useTimeZoneSync(me.data);

  if (meta.data && !isAppSupported(appVersion, meta.data.minAppVersion)) {
    return (
      <Screen centered>
        <View className="items-center gap-3">
          <IconTile name="update" tone="primary" size="lg" round />
          <Text variant="heading" role="heading" aria-level={1} className="text-center">
            Update HeroWeight
          </Text>
          <Text className="text-center text-muted-foreground">
            This version is no longer supported. Install the latest one to keep training.
          </Text>
        </View>
      </Screen>
    );
  }

  if (me.isPending) {
    return <Loading label="Loading your account" />;
  }

  if (me.isError) {
    return (
      <Screen centered>
        <ScreenHeader title="Could not load your account" />
        <ErrorNotice error={me.error} />
        <Button onPress={() => me.refetch()}>
          <ButtonText>Try again</ButtonText>
        </Button>
        <Button variant="ghost" onPress={() => signOut()}>
          <ButtonText>Sign out</ButtonText>
        </Button>
      </Screen>
    );
  }

  if (me.data.banned) {
    return <BannedScreen />;
  }

  // An account from before the age and the terms were asked about says so first, and so does
  // every account when the terms have changed. Only a plain "no" from the backend sends anybody
  // there: an account kept on the phone by an older build says nothing either way.
  const consented = me.data.ageConfirmed !== false && me.data.termsAccepted !== false;
  const hasUsername = consented && Boolean(me.data.username);
  return (
    <>
      <Stack screenOptions={{ headerShown: false }}>
        <Stack.Protected guard={!consented}>
          <Stack.Screen name="consent" />
        </Stack.Protected>
        <Stack.Protected guard={hasUsername}>
          <Stack.Screen name="(tabs)" />
          <Stack.Screen name="settings" />
          <Stack.Screen name="account" />
          <Stack.Screen name="picture" />
          <Stack.Screen name="change-password" />
          <Stack.Screen name="session" />
          <Stack.Screen name="history" />
          <Stack.Screen name="sessions/[id]" />
          <Stack.Screen name="exercises" />
          <Stack.Screen name="plan/[id]" />
          <Stack.Screen name="plan/edit" />
          <Stack.Screen name="plan/build" />
          <Stack.Screen name="quests" />
          <Stack.Screen name="quests/[id]" />
          <Stack.Screen name="records" />
          <Stack.Screen name="records/[id]" />
          <Stack.Screen name="analysis" />
          <Stack.Screen name="analysis/[id]" />
          <Stack.Screen name="analysis/muscles/[muscle]" />
          <Stack.Screen name="reports" />
          <Stack.Screen name="reports/[id]" />
          <Stack.Screen name="ranks" />
          <Stack.Screen name="leaderboards" />
          <Stack.Screen name="leaderboards/[id]" />
          <Stack.Screen name="standing" />
          <Stack.Screen name="players" />
          <Stack.Screen name="players/[id]" />
          <Stack.Screen name="connections" />
          <Stack.Screen name="posts/[id]" />
          <Stack.Screen name="follow-requests" />
          <Stack.Screen name="notifications" />
          <Stack.Screen name="social-settings" />
          <Stack.Screen name="your-data" />
          <Stack.Screen name="plus" />
          <Stack.Screen name="record-video" />
          <Stack.Screen name="admin/reviews" />
          <Stack.Screen name="admin/decided" />
          <Stack.Screen name="admin/players" />
          <Stack.Screen name="admin/player/[id]" />
          <Stack.Screen name="admin/operations" />
          {/* Tries the video upload against the backend, and fails on purpose to try the crash
              report. Not reachable in a release build. */}
          <Stack.Protected guard={__DEV__}>
            <Stack.Screen name="video-trial" />
            <Stack.Screen name="crash-trial" />
          </Stack.Protected>
        </Stack.Protected>
        <Stack.Protected guard={consented && !hasUsername}>
          <Stack.Screen name="onboarding" />
        </Stack.Protected>
      </Stack>
      {/* A new level is shown over whatever screen the player is on. */}
      {hasUsername && <LevelUpWatcher key={me.data.id} userId={me.data.id} />}
    </>
  );
}
