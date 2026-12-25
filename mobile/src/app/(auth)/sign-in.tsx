import { useForm } from '@tanstack/react-form';
import { Link } from 'expo-router';
import { View } from 'react-native';

import { appVersionLabel } from '@/api/context';
import { fieldError, formError } from '@/api/errors';
import { useSignIn } from '@/auth/api';
import { validateEmail, validateRequired } from '@/auth/validation';
import { BrandMark } from '@/ui/brand-mark';
import { Button, ButtonText } from '@/ui/button';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

/** Where a signed-out person lands: the app's mark, the sign-in form, and the way to an account. */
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
    <Screen centered>
      <View className="items-center gap-4 pb-2">
        <BrandMark />
        <View className="items-center gap-1">
          <Text variant="title" role="heading" aria-level={1}>
            HeroWeight
          </Text>
          <Text className="text-center text-muted-foreground">
            Every set counts towards the next level.
          </Text>
        </View>
      </View>

      <View className="gap-4">
        <form.Field name="email" validators={{ onSubmit: ({ value }) => validateEmail(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Email"
              placeholder="you@example.com"
              serverError={fieldError(signIn.error, 'email')}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="email"
              textContentType="emailAddress"
            />
          )}
        </form.Field>
        <View className="gap-1">
          <form.Field
            name="password"
            validators={{ onSubmit: ({ value }) => validateRequired(value) }}>
            {(field) => (
              <TextField
                field={field}
                label="Password"
                secure
                serverError={fieldError(signIn.error, 'password')}
                autoCapitalize="none"
                autoComplete="current-password"
                textContentType="password"
                onSubmitEditing={() => form.handleSubmit()}
              />
            )}
          </form.Field>
          <Link href="/forgot-password" asChild>
            <Button variant="link" size="inline" className="self-end">
              <ButtonText>Forgot your password?</ButtonText>
            </Button>
          </Link>
        </View>

        <ErrorNotice error={formError(signIn.error)} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <SubmitButton submitting={submitting} onPress={() => form.handleSubmit()}>
              Sign in
            </SubmitButton>
          )}
        </form.Subscribe>
      </View>

      <View className="gap-4">
        <View className="flex-row items-center gap-3">
          <Divider className="flex-1" />
          <Text variant="muted">New to HeroWeight?</Text>
          <Divider className="flex-1" />
        </View>
        <Link href="/sign-up" asChild>
          <Button variant="secondary">
            <ButtonText>Create an account</ButtonText>
          </Button>
        </Link>
        <Text variant="muted" className="text-center">
          {appVersionLabel}
        </Text>
      </View>
    </Screen>
  );
}
