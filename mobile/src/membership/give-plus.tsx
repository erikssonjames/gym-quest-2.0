import { View } from 'react-native';

import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { Section } from '@/ui/screen';

import { useGiveMembership, usePlayerMembership } from './api';
import { extendedBy, membershipLine } from './plus';

/** For admins: Plus given to a player by hand, for a tester or to make up for something. */
function GivePlusSection({ userId }: { userId: string }) {
  const membership = usePlayerMembership(userId);
  const give = useGiveMembership(userId);
  const current = membership.data;

  return (
    <Section label="HeroWeight Plus">
      <ErrorNotice error={membership.error ?? give.error} />
      {current && (
        <>
          <Card size="flush">
            <ListRow
              leading={<IconTile name="membership" tone={current.active ? 'primary' : 'neutral'} />}
              title={current.active ? 'Has Plus' : 'Does not have Plus'}
              subtitle={membershipLine(current)}
            />
          </Card>
          <View className="flex-row gap-3">
            <Button
              variant="secondary"
              className="flex-1"
              isDisabled={give.isPending}
              onPress={() => give.mutate(extendedBy(30, current))}>
              <ButtonText>Give 30 days</ButtonText>
            </Button>
            <Button
              variant="secondary"
              className="flex-1"
              isDisabled={give.isPending}
              onPress={() => give.mutate(extendedBy(365, current))}>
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
