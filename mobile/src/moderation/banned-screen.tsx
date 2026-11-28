import { View } from 'react-native';

import { signOut, useMe } from '@/auth/api';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

import { useSanctions } from './api';
import { SanctionCard } from './sanction-card';

/**
 * All a banned account gets to see: that it is banned, why, and the appeal. The backend refuses
 * such an account everything else, so the rest of the app is not shown at all. `Check again` asks
 * whether the ban still stands, which it stops doing the moment a reviewer lifts it.
 */
function BannedScreen() {
  const me = useMe();
  const sanctions = useSanctions();
  // What keeps the account out, first; then whatever else is in place.
  const inPlace = (sanctions.data ?? [])
    .filter((sanction) => !sanction.liftedAt)
    .sort((a, b) => Number(b.kind === 'BAN') - Number(a.kind === 'BAN'));

  return (
    <Screen centered>
      <View className="items-center gap-3">
        <IconTile name="ban" size="lg" round />
        <Text variant="heading" role="heading" aria-level={1} className="text-center">
          Your account is banned
        </Text>
        <Text className="text-center text-muted-foreground">
          You cannot train or earn XP with it for now. Below is why, and how to appeal.
        </Text>
      </View>

      <ErrorNotice error={sanctions.error} />
      {inPlace.map((sanction) => (
        <SanctionCard key={sanction.id} sanction={sanction} />
      ))}

      <View className="gap-3">
        <SubmitButton
          variant="secondary"
          submitting={me.isFetching || sanctions.isFetching}
          onPress={() => {
            me.refetch();
            sanctions.refetch();
          }}>
          Check again
        </SubmitButton>
        <Button variant="ghost" onPress={() => signOut()}>
          <ButtonText>Sign out</ButtonText>
        </Button>
      </View>
    </Screen>
  );
}

export { BannedScreen };
