import '../global.css';

import { QueryClientProvider } from '@tanstack/react-query';
import { DarkTheme, SplashScreen, Stack, ThemeProvider } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';

import { queryClient } from '@/api/query-client';
import { restoreSession, useSession } from '@/auth/session';

// React Navigation paints the area behind screens itself, so it needs the background
// colour as a value. Keep it equal to --background in global.css.
const navigationTheme = {
  ...DarkTheme,
  colors: { ...DarkTheme.colors, background: 'hsl(240, 10%, 4%)' },
};

// The splash screen stays up until it is known whether this device is signed in.
SplashScreen.preventAutoHideAsync();

export default function RootLayout() {
  const session = useSession();

  useEffect(() => {
    restoreSession();
  }, []);

  useEffect(() => {
    if (session.status !== 'loading') {
      SplashScreen.hide();
    }
  }, [session.status]);

  if (session.status === 'loading') {
    return null;
  }
  const signedIn = session.status === 'signedIn';

  // Signing in or out flips the guards, and the router moves to the other group by itself.
  return (
    <QueryClientProvider client={queryClient}>
      <ThemeProvider value={navigationTheme}>
        <StatusBar style="light" />
        <Stack screenOptions={{ headerShown: false }}>
          <Stack.Protected guard={signedIn} redirectTo="/sign-in">
            <Stack.Screen name="(app)" />
          </Stack.Protected>
          <Stack.Protected guard={!signedIn}>
            <Stack.Screen name="(auth)" />
          </Stack.Protected>
        </Stack>
      </ThemeProvider>
    </QueryClientProvider>
  );
}
