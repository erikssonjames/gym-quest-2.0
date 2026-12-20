import { useState } from 'react';
import { View } from 'react-native';

import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ChoiceChips } from '@/ui/choice-chips';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { Section } from '@/ui/screen';

import { useGiveMembership, usePlayerMembership } from './api';
import { extendedBy, membershipLine, tierName, TIERS, type Tier } from './plus';

/** For admins: Plus given to a player by hand, for a tester or to make up for something. */
function GivePlusSection({ userId }: { userId: string }) {
  const membership = usePlayerMembership(userId);
  const give = useGiveMembership(userId);
  const current = membership.data;
  // What is given is what they have, until the admin chooses another.
  const [chosen, setChosen] = useState<Tier>();
  const tier = chosen ?? current?.tier ?? 'PLUS';

  return (
    <Section label="HeroWeight Plus">
      <ErrorNotice error={membership.error ?? give.error} />
      {current && (
        <>
          <Card size="flush">
            <ListRow
              leading={<IconTile name="membership" tone={current.active ? 'primary' : 'neutral'} />}
              title={current.active ? `Has ${tierName(current.tier)}` : 'Does not have Plus'}
              subtitle={membershipLine(current)}
            />
          </Card>
          <ChoiceChips
            label="What to give"
            options={TIERS.map((one) => ({ value: one.tier, label: one.name }))}
            chosen={[tier]}
            onPress={setChosen}
          />
          <View className="flex-row gap-3">
            <Button
              variant="secondary"
              className="flex-1"
              isDisabled={give.isPending}
              onPress={() => give.mutate({ tier, until: extendedBy(30, current) })}>
              <ButtonText>Give 30 days</ButtonText>
            </Button>
            <Button
              variant="secondary"
              className="flex-1"
              isDisabled={give.isPending}
              onPress={() => give.mutate({ tier, until: extendedBy(365, current) })}>
              <ButtonText>Give a year</ButtonText>
            </Button>
          </View>
          {current.active && (
            <Button variant="secondary" isDisabled={give.isPending} onPress={() => give.mutate(null)}>
              <ButtonText>End it now</ButtonText>
            </Button>
          )}
        </>
      )}
    </Section>
  );
}

export { GivePlusSection };
