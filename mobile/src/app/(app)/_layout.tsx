import { Stack } from 'expo-router';
import { ActivityIndicator, View } from 'react-native';

import { signOut, useMe } from '@/auth/api';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * The signed-in part of the app. It needs the user's account before it can show anything, and an
 * account without a username is sent to pick one first.
 */
export default function AppLayout() {
  const me = useMe();

  if (me.isPending) {
    return (
      <View className="flex-1 items-center justify-center bg-background">
        <ActivityIndicator accessibilityLabel="Loading your account" />
      </View>
    );
  }

  if (me.isError) {
    return (
      <Screen>
        <ScreenHeader title="Could not load your account" />
        <ErrorNotice error={me.error} />
        <Button onPress={() => me.refetch()}>
          <Text>Try again</Text>
        </Button>
        <Button variant="ghost" onPress={() => signOut()}>
          <Text>Sign out</Text>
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
        <Stack.Screen name="verify-email" />
        <Stack.Screen name="change-password" />
      </Stack.Protected>
      <Stack.Protected guard={!hasUsername}>
        <Stack.Screen name="onboarding" />
      </Stack.Protected>
    </Stack>
  );
}
