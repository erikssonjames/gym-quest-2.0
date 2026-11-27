import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useRequestPasswordReset } from '@/auth/api';
import { validateEmail } from '@/auth/validation';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { TextField } from '@/ui/text-field';

export default function ForgotPasswordScreen() {
  const request = useRequestPasswordReset();
  const form = useForm({
    defaultValues: { email: '' },
    onSubmit: async ({ value }) => {
      const email = value.email.trim();
      try {
        await request.mutateAsync({ email });
      } catch {
        return; // shown from request.error
      }
      router.push('/reset-password');
    },
  });

  return (
    <Screen>
      <ScreenHeader
        title="Reset your password"
        subtitle="We email a code to the address you signed up with."
        backTo="/sign-in"
      />

      <View className="gap-4">
        <form.Field name="email" validators={{ onSubmit: ({ value }) => validateEmail(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Email"
              placeholder="you@example.com"
              serverError={fieldError(request.error, 'email')}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="email"
              textContentType="emailAddress"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(request.error)} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <SubmitButton submitting={submitting} onPress={() => form.handleSubmit()}>
              Email me a code
            </SubmitButton>
          )}
        </form.Subscribe>
      </View>
    </Screen>
  );
}
