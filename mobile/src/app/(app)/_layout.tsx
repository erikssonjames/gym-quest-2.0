import { Stack } from 'expo-router';

import { signOut, useMe } from '@/auth/api';
import { Button, ButtonText } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';

/**
 * The signed-in part of the app. It needs the user's account before it can show anything, and an
 * account without a username is sent to pick one first.
 */
export default function AppLayout() {
  const me = useMe();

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
        <Stack.Screen name="index" />
        <Stack.Screen name="account" />
        <Stack.Screen name="change-password" />
      </Stack.Protected>
      <Stack.Protected guard={!hasUsername}>
        <Stack.Screen name="onboarding" />
      </Stack.Protected>
    </Stack>
  );
}
