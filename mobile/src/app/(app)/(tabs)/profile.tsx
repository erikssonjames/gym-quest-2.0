import { View } from 'react-native';

import { ApiError, apiBaseUrl } from '@/api/client';
import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { useMe } from '@/auth/api';
import { formatCount } from '@/lib/format';
import { reportingEnabled } from '@/lib/reporting';
import { useSanctions } from '@/moderation/api';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * Profile: who the player is, the way to their own page and their account, and which builds are talking. A player a
 * reviewer decided something about finds the way to it here, and an admin the way to the review
 * queue.
 */
export default function ProfileScreen() {
  const me = useMe();
  const meta = useMeta();
  const sanctions = useSanctions();
  const inPlace = (sanctions.data ?? []).filter((sanction) => !sanction.liftedAt).length;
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

      <Section label="Other players">
        <Card size="flush">
          <ListRow
            href={{ pathname: '/players/[id]', params: { id: user.id } }}
            leading={<IconTile name="players" tone="primary" />}
            title="Your page"
            subtitle="Your posts, as others see them, and who follows you"
          />
          <Divider />
          <ListRow
            href="/social-settings"
            leading={<IconTile name="privacy" />}
            title="Privacy and notifications"
            subtitle="Who sees you, and what is sent to your phone"
          />
        </Card>
      </Section>

      <Section label="Account">
        <Card size="flush">
          <ListRow
            href="/account"
            leading={<IconTile name="profile" tone="primary" />}
            title="Account"
            subtitle="Profile, sign-in and devices"
          />
          <Divider />
          <ListRow
            href="/your-data"
            leading={<IconTile name="yourData" />}
            title="Your data"
            subtitle="A copy of it, your body weight, the privacy policy and the terms"
          />
          {/* Nearly nobody has anything here, and then there is nothing to show the way to. */}
          {sanctions.data && sanctions.data.length > 0 && (
            <>
              <Divider />
              <ListRow
                href="/standing"
                leading={<IconTile name="standing" />}
                title="Account standing"
                subtitle={
                  inPlace > 0
                    ? `${formatCount(inPlace, 'sanction')} in place`
                    : 'Nothing in place any more'
                }
              />
            </>
          )}
        </Card>
      </Section>

      {user.roles.includes('ADMIN') && (
        <Section label="Admin">
          <Card size="flush">
            <ListRow
              href="/admin/reviews"
              leading={<IconTile name="review" tone="primary" />}
              title="Review queue"
              subtitle="Held XP, appeals, videos and reports that wait for a decision"
            />
            <Divider />
            <ListRow
              href="/admin/players"
              leading={<IconTile name="players" tone="primary" />}
              title="Players"
              subtitle="Sessions, trust and sanctions of one player"
            />
            <Divider />
            <ListRow
              href="/admin/operations"
              leading={<IconTile name="operations" tone="primary" />}
              title="Operations"
              subtitle="Data health, jobs and what is waiting"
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
            <Divider />
            <ListRow
              href="/video-trial"
              leading={<IconTile name="video" />}
              title="Video upload trial"
              subtitle="Sends a video through the real pipeline"
            />
            <Divider />
            <ListRow
              href="/crash-trial"
              leading={<IconTile name="error" />}
              title="Crash trial"
              subtitle={
                reportingEnabled
                  ? 'Fails on purpose, to see the report arrive'
                  : 'Fails on purpose. Not reported: no DSN is set'
              }
            />
          </Card>
        </Section>
      )}
    </Screen>
  );
}
