import { useMutation } from '@tanstack/react-query';
import { Fragment } from 'react';
import { View } from 'react-native';

import {
  updateNotificationSettings,
  useNotificationSettings,
  type NotificationSettings,
} from '@/notifications/api';
import { PUSH_GROUPS } from '@/notifications/labels';
import {
  setPostsMilestones,
  setPrivateAccount,
  unblock,
  useBlocks,
  useSocialSettings,
  type PlayerCard,
} from '@/social/api';
import { playerName, playerStanding } from '@/social/labels';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { Segmented } from '@/ui/segmented';
import { ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

const ACCOUNT: { value: 'public' | 'private'; label: string }[] = [
  { value: 'public', label: 'Public' },
  { value: 'private', label: 'Private' },
];

const PUSHED: { value: 'on' | 'off'; label: string }[] = [
  { value: 'on', label: 'On' },
  { value: 'off', label: 'Off' },
];

/**
 * Who sees the player, whether their milestones post themselves, what is sent to their phone, and
 * whom they have blocked. Every choice here takes effect at once.
 */
export default function SocialSettingsScreen() {
  const social = useSocialSettings();
  const pushed = useNotificationSettings();
  const blocks = useBlocks();
  const privacy = useMutation({ mutationFn: setPrivateAccount });
  const posting = useMutation({ mutationFn: setPostsMilestones });
  const push = useMutation({ mutationFn: updateNotificationSettings });

  if (!social.data || !pushed.data) {
    const failed = social.isError ? social : pushed.isError ? pushed : undefined;
    return failed ? (
      <ErrorState error={failed.error} onRetry={() => failed.refetch()} />
    ) : (
      <Loading label="Loading your settings" />
    );
  }
  // A choice shows at once; the backend's answer confirms it or puts it back.
  const isPrivate = privacy.isPending ? privacy.variables : social.data.privateAccount;
  const posts = posting.isPending ? posting.variables.postsMilestones : social.data.postsMilestones;
  const wanted: NotificationSettings = push.isPending ? push.variables : pushed.data;

  return (
    <Screen>
      <ScreenHeader title="Privacy and notifications" backTo="/settings" />

      <Section label="Your account">
        <ErrorNotice error={privacy.error} />
        <Card>
          <Segmented
            label="Who sees your account"
            options={ACCOUNT}
            value={isPrivate ? 'private' : 'public'}
            onChange={(chosen) => privacy.mutate(chosen === 'private')}
            isDisabled={privacy.isPending}
          />
          <Text variant="muted">
            {isPrivate
              ? 'Only your followers see your posts and whom you follow. A new follow asks you first.'
              : 'Anybody can follow you and see your posts. Leaderboards show your name either way.'}
          </Text>
        </Card>
      </Section>

      <Section label="Your feed">
        <ErrorNotice error={posting.error} />
        <Card>
          <View className="gap-0.5">
            <Text variant="strong">Post my milestones</Text>
            <Text variant="muted">
              A new rank, a round level, a badge tier, a journey or skill quest, a personal record,
              a place on a leaderboard
            </Text>
          </View>
          <Segmented
            label="Post my milestones"
            options={PUSHED}
            value={posts ? 'on' : 'off'}
            onChange={(chosen) =>
              posting.mutate({
                privateAccount: social.data.privateAccount,
                postsMilestones: chosen === 'on',
              })
            }
            isDisabled={posting.isPending || privacy.isPending}
          />
          <Text variant="muted">
            {posts
              ? 'Your followers see them on their feed as they happen.'
              : 'Nothing is posted for you. A session you share yourself still is. What you reach meanwhile is not posted later.'}
          </Text>
        </Card>
      </Section>

      <Section label="Sent to your phone">
        <ErrorNotice error={push.error} />
        <Card size="flush">
          {PUSH_GROUPS.map((group, index) => (
            <Fragment key={group.key}>
              {index > 0 && <Divider />}
              <View className="gap-2 px-4 py-3">
                <View className="gap-0.5">
                  <Text variant="strong">{group.title}</Text>
                  <Text variant="muted">{group.detail}</Text>
                </View>
                <Segmented
                  label={group.title}
                  options={PUSHED}
                  value={wanted[group.key] ? 'on' : 'off'}
                  onChange={(chosen) => push.mutate({ ...wanted, [group.key]: chosen === 'on' })}
                  isDisabled={push.isPending}
                />
              </View>
            </Fragment>
          ))}
        </Card>
        <Text variant="muted" className="px-1">
          Everything is listed under Notifications either way. This only decides what reaches the
          phone.
        </Text>
      </Section>

      {blocks.data && blocks.data.length > 0 && (
        <Section label="Blocked players">
          <Card size="flush">
            {blocks.data.map((player, index) => (
              <Fragment key={player.id}>
                {index > 0 && <Divider />}
                <Blocked player={player} />
              </Fragment>
            ))}
          </Card>
        </Section>
      )}
    </Screen>
  );
}

/** One blocked player, with the way to end the block. */
function Blocked({ player }: { player: PlayerCard }) {
  const end = useMutation({ mutationFn: () => unblock(player.id) });
  return (
    <>
      <ListRow
        leading={<IconTile name="ban" />}
        title={playerName(player)}
        subtitle={playerStanding(player)}
        trailing={
          <SubmitButton variant="secondary" size="sm" submitting={end.isPending} onPress={() => end.mutate()}>
            Unblock
          </SubmitButton>
        }
      />
      {end.error && (
        <View className="px-4 pb-3">
          <ErrorNotice error={end.error} />
        </View>
      )}
    </>
  );
}
