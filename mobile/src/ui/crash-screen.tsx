import { View } from 'react-native';

import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Text } from '@/ui/text';

type CrashScreenProps = {
  /** Whether the failure was reported. The screen only says so when it was. */
  reported: boolean;
  /** What to quote when writing in about it: the id of this launch of the app. */
  reference: string;
  onRetry: () => void;
};

/**
 * Shown in place of the whole app when a screen failed to draw. It is neutral, like every error
 * that is not the person's own doing, and offers the one thing that can help: trying again. It
 * stands alone, without anything the app sets up around its screens, because that may be what broke.
 */
function CrashScreen({ reported, reference, onRetry }: CrashScreenProps) {
  return (
    <View className="flex-1 items-center justify-center gap-6 bg-background p-6">
      <View className="max-w-[420px] items-center gap-3">
        <IconTile name="error" size="lg" round />
        <Text variant="heading" role="heading" aria-level={1} className="text-center">
          Something went wrong
        </Text>
        <Text className="text-center text-muted-foreground">
          {reported
            ? 'HeroWeight ran into a problem, and it was reported. Your sessions are safe on this phone.'
            : 'HeroWeight ran into a problem. Your sessions are safe on this phone.'}
        </Text>
        <Text variant="muted" selectable className="text-center">
          Reference: {reference}
        </Text>
      </View>
      <Button onPress={onRetry}>
        <ButtonText>Try again</ButtonText>
      </Button>
    </View>
  );
}

export { CrashScreen };
