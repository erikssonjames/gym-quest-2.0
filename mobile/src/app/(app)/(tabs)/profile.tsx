import { Link } from 'expo-router';
import { Pressable, View } from 'react-native';

import { ApiError, apiBaseUrl } from '@/api/client';
import { appVersion } from '@/api/context';
import { useMeta } from '@/api/meta';
import { useMe } from '@/auth/api';
import { formatCount } from '@/lib/format';
import { reportingEnabled } from '@/lib/reporting';
import { useMembership } from '@/membership/api';
import { membershipLine, tierName } from '@/membership/plus';
import { useSanctions } from '@/moderation/api';
import { useProgression } from '@/progression/api';
import { PlayerAvatar } from '@/social/player-avatar';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { Text } from '@/ui/text';
import { UnreadDot } from '@/ui/unread';
import { useStandingNews } from '@/unread/use-unread';

/**
 * Profile: who the player is, the way to their own page and their account, and which builds are
 * talking. A player a reviewer decided something about finds the way to it here, at the top until
 * they have read it, and an admin the way to the review
 * queue.
 */
export default function ProfileScreen() {
  const me = useMe();
  const meta = useMeta();
  const sanctions = useSanctions();
  const progression = useProgression();
  const membership = useMembership();
  const inPlace = (sanctions.data ?? []).filter((sanction) => !sanction.liftedAt).length;
  const unread = useStandingNews();
  const user = me.data;
  if (!user) {
    return null; // the layout above only renders the tabs once the account has loaded
  }
  const name = user.displayName ?? user.username ?? '';

  return (
    <Screen>
      <ScreenHeader title="Profile" />

      {unread && (
        <Card size="flush" className="overflow-hidden border-2 border-unread">
          <ListRow
            href="/standing"
            leading={<IconTile name="standing" tone="danger" />}
            title="Something was decided about your account"
            titleLines={2}
            subtitle="Read what, and why. You have not opened it yet."
            trailing={<UnreadDot />}
          />
        </Card>
      )}

      <Card>
        <Link href="/picture" asChild>
          <Pressable
            accessibilityRole="link"
            accessibilityLabel="Change your picture, avatar or level card"
            className="active:opacity-80">
            <View className="flex-row items-center gap-4">
              <View>
                <PlayerAvatar animated player={user} size={72} rank={progression.data?.rank.id} />
              </View>
              <View className="min-w-0 flex-1 gap-0.5">
                <Text variant="heading" numberOfLines={1}>
                  {name}
                </Text>
                <Text variant="muted">@{user.username}</Text>
                <Text variant="muted" className="font-semibold text-primary">
                  Customize profile
                </Text>
              </View>
            </View>
          </Pressable>
        </Link>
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
          {/* Out of sight until Plus is on offer, except for somebody who has it. */}
          {membership.data?.shown && (
            <>
              <Divider />
              <ListRow
                href="/plus"
                leading={
                  <IconTile
                    name="membership"
                    tone={membership.data.active ? 'primary' : 'neutral'}
                  />
                }
                title={`HeroWeight ${membership.data.active ? tierName(membership.data.tier) : 'Plus'}`}
                subtitle={membershipLine(membership.data) ?? 'What is in it'}
              />
            </>
          )}
          {/* Nearly nobody has anything here, and then there is nothing to show the way to. */}
          {sanctions.data && sanctions.data.length > 0 && (
            <>
              <Divider />
              <ListRow
                href="/standing"
                leading={<IconTile name="standing" tone={unread ? 'danger' : 'neutral'} />}
                trailing={unread ? <UnreadDot /> : undefined}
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
