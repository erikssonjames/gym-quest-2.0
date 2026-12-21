import { Link } from 'expo-router';

import { useMe } from '@/auth/api';
import { formatCount, formatNumber } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { useProgression } from '@/progression/api';
import { useBadges } from '@/quests/api';
import { useTierMoment } from '@/quests/tier-moment';
import { useRecords } from '@/records/api';
import { PlayerProfile } from '@/social/player-profile';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { RewardEarned } from '@/ui/game/reward';
import { HeldXpRow } from '@/ui/game/rows';
import { ListRow } from '@/ui/list-row';
import { BarButton, Section } from '@/ui/screen';
import { Text } from '@/ui/text';
import { UnreadDot } from '@/ui/unread';
import { useSeeing } from '@/unread/seen';
import { useProgressMark, useStandingNews } from '@/unread/use-unread';

/**
 * Profile: the player's own profile, the same as anybody else sees it, with the way to customize it
 * and, behind the gear, the settings. Its `Progress` part also has what is only the player's: what is
 * held of their XP, and the ways to their records, weekly reports, training analysis and the
 * leaderboards. A player a reviewer decided something about finds the way to it here, at the top
 * until they have read it. What went up (a level, a skill, a badge's tier, a record) is marked on this
 * tab until it is opened, and a badge whose tier the player has not seen yet gets its earned moment at
 * the top, the first time the screen is in front.
 */
export default function ProfileScreen() {
  const me = useMe();
  const unread = useStandingNews();
  const badges = useBadges();
  const user = me.data;
  const reached = useTierMoment(user?.id, badges.data);
  useSeeing('progress', user?.id, useProgressMark());
  if (!user) {
    return null; // the layout above only renders the tabs once the account has loaded
  }

  return (
    <PlayerProfile
      id={user.id}
      actions={
        <Link href="/settings" asChild>
          <BarButton
            icon="settings"
            label="Settings"
            mark={unread && <UnreadDot className="absolute right-1 top-1" />}
          />
        </Link>
      }
      ownProgress={<OwnProgress />}
      top={
        <>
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
          {reached && reached.tierXp !== undefined && (
            <RewardEarned
              key={`${reached.id}:${reached.tier}`}
              label={`Tier ${formatNumber(reached.tier)} unlocked`}
              xp={reached.tierXp}>
              <Text variant="muted">{reached.name}</Text>
            </RewardEarned>
          )}
        </>
      }
    />
  );
}

/** What only the player sees of their own progress: held XP, and the ways into their training. */
function OwnProgress() {
  const progression = useProgression();
  const records = useRecords();
  const membership = useMembership();
  const heldXp = progression.data?.heldXp ?? 0;

  return (
    <>
      {heldXp > 0 && (
        <Card size="flush">
          <HeldXpRow detail="Waits for a reviewer. Not part of your levels yet." xp={heldXp} />
        </Card>
      )}
      <Section label="Your training" icon="personalRecord" tone="record">
        <Card size="flush">
          <ListRow
            href="/records"
            leading={<IconTile name="personalRecord" tone="record" />}
            title="Personal records"
            subtitle={
              records.data
                ? records.data.length > 0
                  ? `Your best in ${formatCount(records.data.length, 'exercise')}`
                  : 'Your best set of every exercise'
                : undefined
            }
          />
          <Divider />
          <ListRow
            href="/reports"
            leading={<IconTile name="weeklyReport" tone="record" />}
            title="Weekly reports"
            subtitle="What each week you trained came to"
          />
          {membership.data?.shown && (
            <>
              <Divider />
              <ListRow
                href="/analysis"
                leading={<IconTile name="analysis" tone="record" />}
                title="Training analysis"
                subtitle={
                  membership.data.active
                    ? 'Periods, muscles and where it is going'
                    : 'Part of HeroWeight Plus'
                }
              />
            </>
          )}
          <Divider />
          <ListRow
            href="/leaderboards"
            leading={<IconTile name="leaderboard" tone="record" />}
            title="Leaderboards"
            subtitle="Sets a reviewer has seen on video"
          />
        </Card>
      </Section>
    </>
  );
}
