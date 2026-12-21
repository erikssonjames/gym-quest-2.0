import { useState } from 'react';

import { reportingEnabled } from '@/lib/reporting';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';

/**
 * Development builds only: fails on purpose, to see what a player sees when a screen cannot be
 * drawn, and to see the report arrive in GlitchTip. One button fails while drawing, which the
 * crash screen catches; the other fails in a handler, which nothing catches and the reporting
 * picks up by itself.
 */
export default function CrashTrialScreen() {
  const [failing, setFailing] = useState(false);
  if (failing) {
    throw new Error('Crash trial: this screen failed to draw, on purpose.');
  }
  return (
    <Screen>
      <ScreenHeader
        title="Crash trial"
        subtitle={
          reportingEnabled
            ? 'Both failures are reported.'
            : 'Nothing is reported: this build has no EXPO_PUBLIC_SENTRY_DSN.'
        }
        backTo="/settings"
      />
      <Card>
        <Text>Fail while drawing. The crash screen takes over, with a way to try again.</Text>
        <Button variant="secondary" onPress={() => setFailing(true)}>
          <ButtonText>Fail to draw</ButtonText>
        </Button>
      </Card>
      <Card>
        <Text>Fail in a handler. The screen stays as it is, and only the report says so.</Text>
        <Button
          variant="secondary"
          onPress={() => {
            throw new Error('Crash trial: a handler failed, on purpose.');
          }}>
          <ButtonText>Fail in a handler</ButtonText>
        </Button>
      </Card>
    </Screen>
  );
}
