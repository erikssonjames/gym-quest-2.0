import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useRequestSignUp } from '@/auth/api';
import { validateEmail, validateNewPassword } from '@/auth/validation';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { TextField } from '@/ui/text-field';

/** First step of signing up: email and password. Nothing is created until the emailed code is entered. */
export default function SignUpScreen() {
  const signUp = useRequestSignUp();
  const form = useForm({
    defaultValues: { email: '', password: '' },
    onSubmit: async ({ value }) => {
      try {
        await signUp.mutateAsync({ email: value.email.trim(), password: value.password });
      } catch {
        return; // shown from signUp.error
      }
      router.push('/confirm-sign-up');
    },
  });

  return (
    <Screen>
      <ScreenHeader
        title="Create your account"
        subtitle="We email you a code to make sure the address is yours."
        backTo="/sign-in"
      />

      <View className="gap-4">
        <form.Field name="email" validators={{ onSubmit: ({ value }) => validateEmail(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Email"
              placeholder="you@example.com"
              serverError={fieldError(signUp.error, 'email')}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="email"
              textContentType="emailAddress"
            />
          )}
        </form.Field>
        <form.Field
          name="password"
          validators={{ onSubmit: ({ value }) => validateNewPassword(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Password"
              secure
              hint="At least 8 characters."
              serverError={fieldError(signUp.error, 'password')}
              autoCapitalize="none"
              autoComplete="new-password"
              textContentType="newPassword"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(signUp.error)} />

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
