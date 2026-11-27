import { useForm } from '@tanstack/react-form';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useSignUp } from '@/auth/api';
import { validateEmail, validateNewPassword } from '@/auth/validation';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

export default function SignUpScreen() {
  const signUp = useSignUp();
  const form = useForm({
    defaultValues: { email: '', password: '' },
    onSubmit: async ({ value }) => {
      // A failure is shown from signUp.error; success moves to the app through the route guards.
      await signUp
        .mutateAsync({ email: value.email.trim(), password: value.password })
        .catch(() => undefined);
    },
  });

  return (
    <Screen>
      <ScreenHeader
        title="Create your account"
        subtitle="We email you a code to confirm the address."
        backTo="/sign-in"
      />

      <View className="gap-4">
        <form.Field name="email" validators={{ onSubmit: ({ value }) => validateEmail(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Email"
              serverError={fieldError(signUp.error, 'email')}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="email"
              textContentType="emailAddress"
            />
          )}
        </form.Field>
        <form.Field name="password" validators={{ onSubmit: ({ value }) => validateNewPassword(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Password"
              hint="At least 8 characters."
              serverError={fieldError(signUp.error, 'password')}
              secureTextEntry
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
            <Button disabled={submitting} onPress={() => form.handleSubmit()}>
              <Text>{submitting ? 'Creating account…' : 'Create account'}</Text>
            </Button>
          )}
        </form.Subscribe>
      </View>
    </Screen>
  );
}
