import { useQuery } from '@tanstack/react-query';
import { Redirect, useLocalSearchParams } from 'expo-router';
import { Fragment } from 'react';
import { Linking, Platform, View } from 'react-native';

import { useMembership } from '@/membership/api';
import { AI_WORKOUTS, featuresOf, FREE_CHART_DAYS, membershipLine, tierName } from '@/membership/plus';
import { Showcase, TrainingPreview } from '@/membership/showcase';
import { readPrices } from '@/membership/store';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

const differences = [
  ['Training and ranks', 'Full access', 'Full access'],
  ['Exercise charts', `${FREE_CHART_DAYS} days`, 'All time'],
  ['Analysis', 'Basic charts', 'Period and muscle comparisons'],
  ['AI workouts', `${AI_WORKOUTS.FREE} total`, `${AI_WORKOUTS.PLUS} every 30 days`],
  ['Portraits', 'Standard and earned', 'Also 12 animated'],
  ['Card styles', '3', '11'],
];

function Plans() {
  const prices = useQuery({
    queryKey: ['plus-prices'],
    queryFn: readPrices,
    staleTime: 300000,
    retry: false,
  });
  const offer = prices.data;
  return (
    <Section label="Monthly and annual plans">
      <Card>
        {offer ? (
          <>
            <Text variant="heading">{offer.monthly} per month</Text>
            <Divider />
            <Text variant="heading">{offer.annual} per year</Text>
            <Text>
              {offer.equivalent} per month{offer.saving ? ` · Save ${offer.saving}% versus monthly` : ''}
            </Text>
            <Text variant="muted">
              Annual billing charges the full year at once. Subscriptions renew at the selected interval until
              cancelled.
            </Text>
          </>
        ) : (
          <Text>
            {prices.isPending
              ? 'Loading plans…'
              : 'Store prices are unavailable. You can still try the previews.'}
          </Text>
        )}
        {prices.isError && (
          <Button variant="secondary" onPress={() => prices.refetch()}>
            <ButtonText>Retry prices</ButtonText>
          </Button>
        )}
        <Text variant="muted">
          Purchases and restoration are unavailable in this build. No payment will be taken.
        </Text>
        {Platform.OS === 'ios' && (
          <Button
            variant="link"
            onPress={() => Linking.openURL('https://apps.apple.com/account/subscriptions')}>
            <ButtonText>Manage Apple subscriptions</ButtonText>
          </Button>
        )}
      </Card>
    </Section>
  );
}

export default function PlusScreen() {
  const membership = useMembership();
  const params = useLocalSearchParams<{ avatar?: string; card?: string }>();
  if (!membership.data) {
    return membership.error ? (
      <ErrorState error={membership.error} onRetry={() => membership.refetch()} />
    ) : (
      <Loading label="Loading HeroWeight Plus" />
    );
  }
  if (!membership.data.shown) return <Redirect href="/settings" />;
  const { active, tier, until } = membership.data;
  const benefits = active && tier ? featuresOf(tier).filter((f) => f.ready && f.href) : [];
  return (
    <Screen>
      <ScreenHeader
        title="HeroWeight Plus"
        backTo="/settings"
        subtitle={
          active
            ? [`You have ${tierName(tier)}`, membershipLine(membership.data)].filter(Boolean).join(' · ')
            : until
              ? membershipLine(membership.data)
              : 'Swipe through the collection and tap to try a look.'
        }
      />
      <Showcase avatar={params.avatar} card={params.card} />
      {benefits.length > 0 && (
        <Section label={`Open your ${tierName(tier)} tools`}>
          <Card size="flush">
            {benefits.map((f, i) => (
              <Fragment key={f.id}>
                {i > 0 && <Divider />}
                <ListRow title={f.title} subtitle={f.line} href={f.href} titleLines={2} />
              </Fragment>
            ))}
          </Card>
        </Section>
      )}
      <Section label="Explore the tools">
        <TrainingPreview />
      </Section>
      <Section label="Compare plans">
        <Card>
          {[['Feature', 'Free', 'Plus'], ...differences].map(([label, free, plus], i) => (
            <Fragment key={label}>
              {i > 0 && <Divider />}
              <View className="flex-row gap-2">
                <Text variant="strong" className="flex-1">
                  {label}
                </Text>
                <Text className="flex-1">{free}</Text>
                <Text variant="strong" className="flex-1 text-primary">
                  {plus}
                </Text>
              </View>
            </Fragment>
          ))}
        </Card>
        <Text variant="muted">
          Every workout, record and earned reward stays yours. Everyone earns XP, ranks and leaderboard places
          by training.
        </Text>
      </Section>
      <Plans />
    </Screen>
  );
}
