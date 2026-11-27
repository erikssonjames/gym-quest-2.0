import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useRequestPasswordReset } from '@/auth/api';
import { validateEmail } from '@/auth/validation';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';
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
        subtitle="Enter the email you signed up with and we send you a code."
        backTo="/sign-in"
      />

      <View className="gap-4">
        <form.Field name="email" validators={{ onSubmit: ({ value }) => validateEmail(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Email"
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
            <Button disabled={submitting} onPress={() => form.handleSubmit()}>
              <Text>{submitting ? 'Sending…' : 'Email me a code'}</Text>
            </Button>
          )}
        </form.Subscribe>
      </View>
    </Screen>
  );
}
