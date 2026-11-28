import { View } from 'react-native';

import { acknowledgeRestored, useSession } from '@/auth/session';
import { formatLongDate } from '@/lib/format';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * Train: where a workout starts. The order is fixed by the design system: header with the date and
 * the streak, level card, `Start workout`, today's quests, recent sessions. The streak, the level
 * card and the quests join when there is something to show in them (sections 4 and 7); until then
 * they are left out rather than shown empty.
 */
export default function TrainScreen() {
  const session = useSession();

  return (
    <Screen>
      <ScreenHeader title="Train" subtitle={formatLongDate(new Date())} />

      {session.status === 'signedIn' && session.restored && (
        <Card>
          <View className="flex-row items-center gap-3">
            <IconTile name="done" tone="success" />
            <View className="flex-1 gap-0.5">
              <Text variant="strong">Welcome back</Text>
              <Text variant="muted">Signing in cancelled the deletion of your account.</Text>
            </View>
          </View>
          <Button variant="secondary" onPress={acknowledgeRestored}>
            <ButtonText>OK</ButtonText>
          </Button>
        </Card>
      )}

      {/* Disabled until workouts can be logged. */}
      <Button isDisabled>
        <ButtonIcon as={iconFor('train')} />
        <ButtonText>Start workout</ButtonText>
      </Button>

      <Section label="Recent sessions">
        <Card size="flush">
          <EmptyState
            icon="session"
            title="No sessions yet"
            line="Workouts you finish show up here."
          />
        </Card>
      </Section>
    </Screen>
  );
}
