import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useRequestSignUp } from '@/auth/api';
import { validateEmail, validateNewPassword } from '@/auth/validation';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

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
        subtitle="We email you a code first. Your account is created when you enter it."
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
              <Text>{submitting ? 'Sending code…' : 'Email me a code'}</Text>
            </Button>
          )}
        </form.Subscribe>
      </View>
    </Screen>
  );
}
