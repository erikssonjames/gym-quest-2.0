import { Link } from 'expo-router';
import { Pressable, View } from 'react-native';

import { ApiError, apiBaseUrl } from '@/api/client';
import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { useMe } from '@/auth/api';
import { acknowledgeRestored, useSession } from '@/auth/session';
import { isAppSupported } from '@/lib/version';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * Home, for now: who is signed in, and the build information from the walking skeleton.
 * Section 2 replaces it with the real app shell.
 */
export default function HomeScreen() {
  const session = useSession();
  const me = useMe();
  const meta = useMeta();
  const user = me.data;

  return (
    <Screen>
      <ScreenHeader title="GymQuest" />

      {session.status === 'signedIn' && session.restored && (
        <Card>
          <View className="flex-row items-center gap-3">
            <IconTile name="done" tone="success" />
            <View className="flex-1 gap-0.5">
              <Text variant="strong">Welcome back</Text>
              <Text variant="muted">Signing in cancelled the deletion of your account.</Text>
            </View>
          </View>
          <Button variant="secondary" onPress={acknowledgeRestored}>
            <ButtonText>OK</ButtonText>
          </Button>
        </Card>
      )}

      {user && (
        <Section label="Account">
          <Link href="/account" asChild>
            <Pressable accessibilityRole="link">
              <Card size="flush">
                <View className="min-h-16 flex-row items-center gap-3 px-4 py-3">
                  <IconTile name="profile" tone="primary" />
                  <View className="flex-1 gap-0.5">
                    <Text variant="strong">{user.displayName ?? user.username}</Text>
                    <Text variant="muted">@{user.username} · profile, devices, sign out</Text>
                  </View>
                </View>
              </Card>
            </Pressable>
          </Link>
        </Section>
      )}

      <Section label="Build">
        <Card size="flush">
          <Row label="App" value={appVersion} />
          <Divider />
          {meta.data ? (
            <>
              <Row label="Backend" value={`${meta.data.version} · ${meta.data.commit}`} />
              <Divider />
              <Row label="Oldest supported app" value={meta.data.minAppVersion} />
            </>
          ) : (
            <Row label="Backend" value={meta.isError ? 'Unreachable' : 'Connecting…'} />
          )}
        </Card>
        <Text variant="muted" className="px-1">
          {apiBaseUrl}
        </Text>

        {meta.isError && (
          <View className="gap-2">
            <Text variant="muted" className="px-1 text-destructive">
              {meta.error.message}
              {meta.error instanceof ApiError && meta.error.requestId
                ? ` · Reference: ${meta.error.requestId}`
                : ''}
            </Text>
            <Button variant="secondary" onPress={() => meta.refetch()}>
              <ButtonText>Try again</ButtonText>
            </Button>
          </View>
        )}
        {meta.data && !isAppSupported(appVersion, meta.data.minAppVersion) && (
          <Text variant="muted" className="px-1 text-destructive">
            This app version is no longer supported. Update to keep using GymQuest.
          </Text>
        )}
      </Section>
    </Screen>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <View className="min-h-13 flex-row items-center justify-between gap-3 px-4 py-3">
      <Text variant="muted">{label}</Text>
      <Text variant="strong" className="tabular-nums">
        {value}
      </Text>
    </View>
  );
}
