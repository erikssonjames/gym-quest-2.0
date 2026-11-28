import { View } from 'react-native';

import { describeError } from '@/api/errors';
import { IconTile, type IconName } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Text } from '@/ui/text';

type EmptyStateProps = {
  icon: IconName;
  title: string;
  /** At most one line under the title. */
  line?: string;
};

/** What a list shows when it has nothing in it yet. It sits inside the list's card. */
function EmptyState({ icon, title, line }: EmptyStateProps) {
  return (
    <View className="items-center gap-2 px-6 py-8">
      <IconTile name={icon} size="lg" round />
      <Text variant="strong" className="text-center">
        {title}
      </Text>
      {line && (
        <Text variant="muted" className="text-center">
          {line}
        </Text>
      )}
    </View>
  );
}

type ErrorStateProps = {
  error: unknown;
  onRetry?: () => void;
};

/**
 * Shown alone, in place of a screen whose data could not be loaded. It is neutral: `danger` is for
 * things the person did. The reference is the request id, to quote when reporting the failure.
 */
function ErrorState({ error, onRetry }: ErrorStateProps) {
  const { message, requestId } = describeError(error);
  return (
    <View className="flex-1 items-center justify-center gap-3 bg-background p-6">
      <View className="items-center gap-1">
        <Text variant="muted" className="text-center">
          {message}
        </Text>
        {requestId && (
          <Text variant="muted" className="text-center">
            Reference: {requestId}
          </Text>
        )}
      </View>
      {onRetry && (
        <Button variant="secondary" onPress={onRetry}>
          <ButtonText>Try again</ButtonText>
        </Button>
      )}
    </View>
  );
}

export { EmptyState, ErrorState };
