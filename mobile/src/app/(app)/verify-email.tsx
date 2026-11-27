import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useConfirmEmail, useMe, useSendEmailVerification } from '@/auth/api';
import { validateCode } from '@/auth/validation';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

export default function VerifyEmailScreen() {
  const me = useMe();
  const confirm = useConfirmEmail();
  const resend = useSendEmailVerification();
  const form = useForm({
    defaultValues: { code: '' },
    onSubmit: async ({ value }) => {
      try {
        await confirm.mutateAsync({ code: value.code.trim() });
      } catch {
        return; // shown from confirm.error
      }
      if (router.canGoBack()) {
        router.back();
      } else {
        router.replace('/');
      }
    },
  });

  return (
    <Screen>
      <ScreenHeader
        title="Confirm your email"
        subtitle={`Enter the 6-digit code we sent to ${me.data?.email ?? 'your email address'}.`}
        backTo="/"
      />

      <View className="gap-4">
        <form.Field name="code" validators={{ onSubmit: ({ value }) => validateCode(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Code"
              serverError={fieldError(confirm.error, 'code')}
              keyboardType="number-pad"
              maxLength={6}
              autoComplete="one-time-code"
              textContentType="oneTimeCode"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(confirm.error)} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <Button disabled={submitting} onPress={() => form.handleSubmit()}>
              <Text>{submitting ? 'Checking…' : 'Confirm'}</Text>
            </Button>
          )}
        </form.Subscribe>
      </View>

      <View className="gap-3">
        <Button variant="ghost" disabled={resend.isPending} onPress={() => resend.mutate()}>
          <Text>{resend.isPending ? 'Sending…' : 'Send a new code'}</Text>
        </Button>
        {resend.isSuccess && (
          <Text variant="muted" className="text-center">
            A new code is on its way. The earlier one no longer works.
          </Text>
        )}
        <ErrorNotice error={resend.error} />
      </View>
    </Screen>
  );
}
