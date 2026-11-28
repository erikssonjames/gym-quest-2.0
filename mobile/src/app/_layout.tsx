import '../global.css';

import { PersistQueryClientProvider } from '@tanstack/react-query-persist-client';
import { DarkTheme, DefaultTheme, SplashScreen, Stack, ThemeProvider } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';
import { useCSSVariable, useUniwind } from 'uniwind';

import { persistOptions } from '@/api/persistence';
import { queryClient } from '@/api/query-client';
import { restoreSession, useSession } from '@/auth/session';
import { GluestackUIProvider } from '@/ui/gluestack-ui-provider';

// The splash screen stays up until it is known whether this device is signed in.
SplashScreen.preventAutoHideAsync();

/**
 * React Navigation paints the area behind and between screens itself, so it needs the colours as
 * values. They are read from the design tokens, in whichever theme is active.
 */
function useNavigationTheme() {
  const { theme } = useUniwind();
  const [background, card, text, border, primary, notification] = useCSSVariable([
    '--color-background',
    '--color-card',
    '--color-foreground',
    '--color-border',
    '--color-primary',
    '--color-destructive',
  ]);
  const base = theme === 'dark' ? DarkTheme : DefaultTheme;
  const colour = <T,>(value: string | number | undefined, fallback: T) =>
    typeof value === 'string' ? value : fallback;
  return {
    dark: theme === 'dark',
    navigation: {
      ...base,
      colors: {
        background: colour(background, base.colors.background),
        card: colour(card, base.colors.card),
        text: colour(text, base.colors.text),
        border: colour(border, base.colors.border),
        primary: colour(primary, base.colors.primary),
        notification: colour(notification, base.colors.notification),
      },
    },
  };
}

export default function RootLayout() {
  const session = useSession();
  const theme = useNavigationTheme();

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

  // Signing in or out flips the guards, and the router moves to the other group by itself. The
  // provider first puts back the answers kept on the phone, so the app opens without a connection.
  return (
    <PersistQueryClientProvider client={queryClient} persistOptions={persistOptions}>
      <GluestackUIProvider>
        <ThemeProvider value={theme.navigation}>
          <StatusBar style={theme.dark ? 'light' : 'dark'} />
          <Stack screenOptions={{ headerShown: false }}>
            <Stack.Protected guard={signedIn} redirectTo="/sign-in">
              <Stack.Screen name="(app)" />
            </Stack.Protected>
            <Stack.Protected guard={!signedIn}>
              <Stack.Screen name="(auth)" />
            </Stack.Protected>
            {/* The component gallery, with made-up data. Not reachable in a release build. */}
            <Stack.Protected guard={__DEV__}>
              <Stack.Screen name="gallery" />
            </Stack.Protected>
          </Stack>
        </ThemeProvider>
      </GluestackUIProvider>
    </PersistQueryClientProvider>
  );
}
