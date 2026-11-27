import { View } from 'react-native';

import { describeError } from '@/api/errors';
import { Alert, AlertIcon, AlertText } from '@/ui/alert';
import { iconFor } from '@/ui/app-icon';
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
    <Alert variant="destructive" role="alert">
      <AlertIcon as={iconFor('error')} />
      <View className="flex-1 gap-1">
        <AlertText>{message}</AlertText>
        {requestId && (
          <Text variant="muted" className="text-[12px] leading-4">
            Reference: {requestId}
          </Text>
        )}
      </View>
    </Alert>
  );
}

export { ErrorNotice };
