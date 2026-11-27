import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { requestedPasswordResetEmail, useConfirmPasswordReset } from '@/auth/api';
import { validateCode, validateEmail, validateNewPassword } from '@/auth/validation';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

export default function ResetPasswordScreen() {
  const confirm = useConfirmPasswordReset();
  const form = useForm({
    defaultValues: { email: requestedPasswordResetEmail(), code: '', newPassword: '' },
    onSubmit: async ({ value }) => {
      await confirm
        .mutateAsync({
          email: value.email.trim(),
          code: value.code.trim(),
          newPassword: value.newPassword,
        })
        .catch(() => undefined);
    },
  });

  if (confirm.isSuccess) {
    return (
      <Screen>
        <ScreenHeader
          title="Password changed"
          subtitle="You have been signed out on all your devices. Sign in with the new password."
        />
        <Button onPress={() => router.dismissTo('/sign-in')}>
          <Text>Go to sign in</Text>
        </Button>
      </Screen>
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title="Choose a new password"
        subtitle="If that email has an account, a 6-digit code is on its way to it."
        backTo="/forgot-password"
      />

      <View className="gap-4">
        <form.Field name="email" validators={{ onSubmit: ({ value }) => validateEmail(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Email"
              serverError={fieldError(confirm.error, 'email')}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="email"
            />
          )}
        </form.Field>
        <form.Field name="code" validators={{ onSubmit: ({ value }) => validateCode(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Code from the email"
              serverError={fieldError(confirm.error, 'code')}
              keyboardType="number-pad"
              maxLength={6}
              autoComplete="one-time-code"
              textContentType="oneTimeCode"
            />
          )}
        </form.Field>
        <form.Field
          name="newPassword"
          validators={{ onSubmit: ({ value }) => validateNewPassword(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="New password"
              hint="At least 8 characters."
              serverError={fieldError(confirm.error, 'newPassword')}
              secureTextEntry
              autoCapitalize="none"
              autoComplete="new-password"
              textContentType="newPassword"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(confirm.error)} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <Button disabled={submitting} onPress={() => form.handleSubmit()}>
              <Text>{submitting ? 'Saving…' : 'Set new password'}</Text>
            </Button>
          )}
        </form.Subscribe>
      </View>
    </Screen>
  );
}
