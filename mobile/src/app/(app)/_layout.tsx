import { Stack } from 'expo-router';
import { View } from 'react-native';

import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { signOut, useMe } from '@/auth/api';
import { isAppSupported } from '@/lib/version';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * The signed-in part of the app: the tabs, and the screens that open over them. It needs the
 * user's account before it can show anything, and an account without a username is sent to pick
 * one first. A build the backend no longer supports gets no further than being told to update.
 */
export default function AppLayout() {
  const me = useMe();
  const meta = useMeta();

  if (meta.data && !isAppSupported(appVersion, meta.data.minAppVersion)) {
    return (
      <Screen centered>
        <View className="items-center gap-3">
          <IconTile name="update" tone="primary" size="lg" round />
          <Text variant="heading" role="heading" aria-level={1} className="text-center">
            Update GymQuest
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

  const hasUsername = Boolean(me.data.username);
  return (
    <Stack screenOptions={{ headerShown: false }}>
      <Stack.Protected guard={hasUsername}>
        <Stack.Screen name="(tabs)" />
        <Stack.Screen name="account" />
        <Stack.Screen name="change-password" />
      </Stack.Protected>
      <Stack.Protected guard={!hasUsername}>
        <Stack.Screen name="onboarding" />
      </Stack.Protected>
    </Stack>
  );
}
