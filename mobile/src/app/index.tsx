import { View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { ApiError, apiBaseUrl } from '@/api/client';
import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { isAppSupported } from '@/lib/version';
import { Button } from '@/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/ui/card';
import { Text } from '@/ui/text';

/**
 * The walking-skeleton screen: proves the app reaches the backend and that each side knows
 * the other's version. Section 2 replaces it with the real app shell.
 */
export default function StatusScreen() {
  const insets = useSafeAreaInsets();
  const meta = useMeta();

  return (
    <View
      className="flex-1 gap-6 bg-background px-5"
      style={{ paddingTop: insets.top + 24, paddingBottom: insets.bottom + 24 }}>
      <View className="gap-1">
        <Text variant="h1" className="text-left">
          GymQuest
        </Text>
        <Text variant="muted">Foundation build</Text>
      </View>

      <Card>
        <CardHeader>
          <CardTitle>This app</CardTitle>
        </CardHeader>
        <CardContent>
          <Row label="Version" value={appVersion} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Backend</CardTitle>
          <CardDescription>{apiBaseUrl}</CardDescription>
        </CardHeader>
        <CardContent className="gap-3">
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
              <Row label="Version" value={meta.data.version} />
              <Row label="Commit" value={meta.data.commit} />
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
    </View>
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
