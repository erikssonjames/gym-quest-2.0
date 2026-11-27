import { useForm } from '@tanstack/react-form';
import { Link } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useSignIn } from '@/auth/api';
import { validateEmail, validateRequired } from '@/auth/validation';
import { Button } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen } from '@/ui/screen';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

export default function SignInScreen() {
  const signIn = useSignIn();
  const form = useForm({
    defaultValues: { email: '', password: '' },
    onSubmit: async ({ value }) => {
      // A failure is shown from signIn.error; success moves to the app through the route guards.
      await signIn
        .mutateAsync({ email: value.email.trim(), password: value.password })
        .catch(() => undefined);
    },
  });

  return (
    <Screen>
      <View className="gap-1">
        <Text variant="h1" className="text-left">
          GymQuest
        </Text>
        <Text variant="muted">Sign in to pick up where you left off.</Text>
      </View>

      <View className="gap-4">
        <form.Field name="email" validators={{ onSubmit: ({ value }) => validateEmail(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Email"
              serverError={fieldError(signIn.error, 'email')}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="email"
              textContentType="emailAddress"
            />
          )}
        </form.Field>
        <form.Field name="password" validators={{ onSubmit: ({ value }) => validateRequired(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Password"
              serverError={fieldError(signIn.error, 'password')}
              secureTextEntry
              autoCapitalize="none"
              autoComplete="current-password"
              textContentType="password"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(signIn.error)} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <Button disabled={submitting} onPress={() => form.handleSubmit()}>
              <Text>{submitting ? 'Signing in…' : 'Sign in'}</Text>
            </Button>
          )}
        </form.Subscribe>
      </View>

      <View className="items-center gap-1">
        <Link href="/forgot-password" asChild>
          <Button variant="link">
            <Text>Forgot your password?</Text>
          </Button>
        </Link>
        <Link href="/sign-up" asChild>
          <Button variant="link">
            <Text>New here? Create an account</Text>
          </Button>
        </Link>
      </View>
    </Screen>
  );
}
