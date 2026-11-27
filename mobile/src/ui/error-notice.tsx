import { View } from 'react-native';

import { describeError } from '@/api/errors';
import { Text } from '@/ui/text';

/**
 * Says what went wrong, with the reference to quote when reporting it. The reference is the
 * request id, which finds the matching lines in the backend log.
 */
function ErrorNotice({ error }: { error: unknown }) {
  if (!error) {
    return null;
  }
  const { message, requestId } = describeError(error);
  return (
    <View className="gap-1 rounded-md border border-destructive px-3 py-2" role="alert">
      <Text className="text-sm text-destructive">{message}</Text>
      {requestId && (
        <Text variant="muted" className="text-xs">
          Reference: {requestId}
        </Text>
      )}
    </View>
  );
}

export { ErrorNotice };
