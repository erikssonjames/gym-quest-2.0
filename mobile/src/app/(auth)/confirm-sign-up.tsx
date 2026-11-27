import { useForm } from '@tanstack/react-form';
import { Redirect } from 'expo-router';
import { View } from 'react-native';

import { fieldError } from '@/api/errors';
import { pendingSignUpEmail, useConfirmSignUp, useResendSignUpCode } from '@/auth/api';
import { validateCode } from '@/auth/validation';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

/**
 * Second step of signing up: the code from the email. The account is created here, not before, so
 * only someone who can read the address ends up with an account for it.
 */
export default function ConfirmSignUpScreen() {
  const email = pendingSignUpEmail();
  const confirm = useConfirmSignUp();
  const resend = useResendSignUpCode();
  const form = useForm({
    defaultValues: { code: '' },
    onSubmit: async ({ value }) => {
      // A failure is shown from confirm.error; success moves to the app through the route guards.
      await confirm.mutateAsync({ code: value.code.trim() }).catch(() => undefined);
    },
  });

  // Nothing to confirm: the screen was opened directly, or the app was restarted in between.
  if (!email && !confirm.isSuccess) {
    return <Redirect href="/sign-up" />;
  }

  const codeError = fieldError(confirm.error, 'code');
  return (
    <Screen>
      <ScreenHeader
        title="Check your email"
        subtitle={`We sent a 6-digit code to ${email}. Enter it to create your account.`}
        backTo="/sign-up"
      />

      <View className="gap-4">
        <form.Field name="code" validators={{ onSubmit: ({ value }) => validateCode(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Code"
              serverError={codeError}
              keyboardType="number-pad"
              maxLength={6}
              autoComplete="one-time-code"
              textContentType="oneTimeCode"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        {/* Anything that is not about the code itself, such as the address having an account already. */}
        <ErrorNotice error={codeError ? undefined : confirm.error} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <Button disabled={submitting} onPress={() => form.handleSubmit()}>
              <Text>{submitting ? 'Creating account…' : 'Create account'}</Text>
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
