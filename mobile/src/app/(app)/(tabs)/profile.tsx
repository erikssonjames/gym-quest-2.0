import { View } from 'react-native';

import { ApiError, apiBaseUrl } from '@/api/client';
import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { useMe } from '@/auth/api';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * Profile: who the player is, the way to their account, and which builds are talking. An admin
 * also finds the way to the held XP here.
 */
export default function ProfileScreen() {
  const me = useMe();
  const meta = useMeta();
  const user = me.data;
  if (!user) {
    return null; // the layout above only renders the tabs once the account has loaded
  }
  const name = user.displayName ?? user.username ?? '';

  return (
    <Screen>
      <ScreenHeader title="Profile" />

      <Card>
        <View className="flex-row items-center gap-3">
          <View
            accessibilityElementsHidden
            importantForAccessibility="no-hide-descendants"
            className="h-14 w-14 items-center justify-center rounded-full bg-primary-soft">
            <Text variant="reward" className="text-primary">
              {name.charAt(0).toUpperCase()}
            </Text>
          </View>
          <View className="min-w-0 flex-1 gap-0.5">
            <Text variant="heading" numberOfLines={1}>
              {name}
            </Text>
            <Text variant="muted">@{user.username}</Text>
          </View>
        </View>
      </Card>

      <Section label="Account">
        <Card size="flush">
          <ListRow
            href="/account"
            leading={<IconTile name="profile" tone="primary" />}
            title="Account"
            subtitle="Profile, sign-in and devices"
          />
        </Card>
      </Section>

      {user.roles.includes('ADMIN') && (
        <Section label="Admin">
          <Card size="flush">
            <ListRow
              href="/admin/holds"
              leading={<IconTile name="review" tone="primary" />}
              title="Held XP"
              subtitle="Sessions that wait for a review"
            />
          </Card>
        </Section>
      )}

      <Section label="About">
        <Card size="flush">
          <ListRow
            leading={<IconTile name="appVersion" />}
            title="App"
            subtitle={`Version ${appVersion}`}
          />
          <Divider />
          <ListRow
            leading={<IconTile name="server" />}
            title="Server"
            subtitle={
              meta.data
                ? `Version ${meta.data.version} · ${meta.data.commit}`
                : meta.isError
                  ? 'Unreachable'
                  : 'Connecting…'
            }
          />
        </Card>
        {meta.isError && (
          <View className="gap-2">
            <Text variant="muted" className="px-1">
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
      </Section>

      {__DEV__ && (
        <Section label="Development">
          <Card size="flush">
            <ListRow
              href="/gallery"
              leading={<IconTile name="gallery" />}
              title="Component gallery"
              subtitle={apiBaseUrl}
            />
          </Card>
        </Section>
      )}
    </Screen>
  );
}
