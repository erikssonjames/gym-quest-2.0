import { Link } from 'expo-router';
import { View } from 'react-native';

import { ApiError, apiBaseUrl } from '@/api/client';
import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { useMe } from '@/auth/api';
import { acknowledgeRestored, useSession } from '@/auth/session';
import { isAppSupported } from '@/lib/version';
import { Button } from '@/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/ui/card';
import { Screen } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * Home, for now: who is signed in, what their account still needs, and the build information from
 * the walking skeleton. Section 2 replaces it with the real app shell.
 */
export default function HomeScreen() {
  const session = useSession();
  const me = useMe();
  const meta = useMeta();
  const user = me.data;

  return (
    <Screen>
      <View className="gap-1">
        <Text variant="h1" className="text-left">
          GymQuest
        </Text>
        {user && <Text variant="muted">Signed in as {user.displayName ?? user.username}</Text>}
      </View>

      {session.status === 'signedIn' && session.restored && (
        <Card>
          <CardHeader>
            <CardTitle>Welcome back</CardTitle>
            <CardDescription>
              Signing in cancelled the deletion of your account. Everything is as you left it.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <Button variant="secondary" onPress={acknowledgeRestored}>
              <Text>OK</Text>
            </Button>
          </CardContent>
        </Card>
      )}

      {user?.email && !user.emailVerified && (
        <Card>
          <CardHeader>
            <CardTitle>Confirm your email</CardTitle>
            <CardDescription>
              We sent a code to {user.email}. Confirming it lets you recover the account if you lose
              your password.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <Link href="/verify-email" asChild>
              <Button>
                <Text>Enter the code</Text>
              </Button>
            </Link>
          </CardContent>
        </Card>
      )}

      <Card>
        <CardHeader>
          <CardTitle>Account</CardTitle>
          {user && <CardDescription>@{user.username}</CardDescription>}
        </CardHeader>
        <CardContent>
          <Link href="/account" asChild>
            <Button variant="secondary">
              <Text>Profile, devices and sign out</Text>
            </Button>
          </Link>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Build</CardTitle>
          <CardDescription>{apiBaseUrl}</CardDescription>
        </CardHeader>
        <CardContent className="gap-3">
          <Row label="App version" value={appVersion} />
          {meta.isPending && <Text variant="muted">Connecting…</Text>}

          {meta.isError && (
            <>
              <Text className="text-destructive">Could not reach the backend.</Text>
              <Text variant="muted">{meta.error.message}</Text>
              {meta.error instanceof ApiError && meta.error.requestId && (
                <Text variant="muted">Reference: {meta.error.requestId}</Text>
              )}
              <Button variant="secondary" onPress={() => meta.refetch()}>
                <Text>Try again</Text>
              </Button>
            </>
          )}

          {meta.data && (
            <>
              <Row label="Backend version" value={meta.data.version} />
              <Row label="Backend commit" value={meta.data.commit} />
              <Row label="Oldest supported app" value={meta.data.minAppVersion} />
              {!isAppSupported(appVersion, meta.data.minAppVersion) && (
                <Text className="text-destructive">
                  This app version is no longer supported. Update to keep using GymQuest.
                </Text>
              )}
            </>
          )}
        </CardContent>
      </Card>
    </Screen>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <View className="flex-row items-center justify-between">
      <Text variant="muted">{label}</Text>
      <Text className="font-mono text-sm">{value}</Text>
    </View>
  );
}
