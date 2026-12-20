import { Redirect } from 'expo-router';
import { Fragment } from 'react';

import { useMembership } from '@/membership/api';
import { membershipLine, PLUS_FEATURES } from '@/membership/plus';
import { IconTile } from '@/ui/app-icon';
import { Badge, BadgeText } from '@/ui/badge';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * HeroWeight Plus: whether the player has it, what is in it, and what will never be. It cannot be
 * bought yet, and says so. Nobody is sent here unasked: the way to it is the row on Profile, and
 * later the things that need it.
 */
export default function PlusScreen() {
  const membership = useMembership();
  if (!membership.data) {
    return membership.error ? (
      <ErrorState error={membership.error} onRetry={() => membership.refetch()} />
    ) : (
      <Loading label="Loading HeroWeight Plus" />
    );
  }
  if (!membership.data.shown) {
    return <Redirect href="/profile" />;
  }
  const { active, until } = membership.data;

  return (
    <Screen>
      <ScreenHeader
        title="HeroWeight Plus"
        subtitle="More tools and looks for those who want to support the game."
        backTo="/profile"
      />

      <Card size="flush">
        <ListRow
          leading={<IconTile name="membership" tone={active ? 'primary' : 'neutral'} />}
          title={active ? 'You have Plus' : until ? 'Your Plus has ended' : 'You do not have Plus'}
          subtitle={membershipLine(membership.data) ?? 'It cannot be bought yet.'}
        />
      </Card>

      <Section label="What is in it">
        <Card size="flush">
          {PLUS_FEATURES.map((feature, index) => (
            <Fragment key={feature.title}>
              {index > 0 && <Divider />}
              <ListRow
                leading={<IconTile name={feature.icon} tone="primary" />}
                title={feature.title}
                href={active ? feature.href : undefined}
                titleLines={2}
                subtitle={feature.line}
                trailing={
                  feature.ready ? undefined : (
                    <Badge>
                      <BadgeText>Coming</BadgeText>
                    </Badge>
                  )
                }
              />
            </Fragment>
          ))}
        </Card>
      </Section>

      <Section label="What it never is">
        <Card>
          <Text className="text-muted-foreground">
            Everything you can do in HeroWeight today stays free. XP, ranks, quests, badges and
            places on a leaderboard are earned by training and cannot be bought, with Plus or
            without it.
          </Text>
        </Card>
      </Section>
    </Screen>
  );
}
