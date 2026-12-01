import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useMeta } from '@/api/meta';
import { useRequestSignUp } from '@/auth/api';
import { validateEmail, validateNewPassword } from '@/auth/validation';
import { Agreement, BirthDateField, useSignUpDetails } from '@/legal/sign-up-details';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { TextField } from '@/ui/text-field';

/**
 * First step of signing up: email, password, how old the person is, and their agreement to the
 * terms. Nothing is created until the emailed code is entered, and somebody too young is told so
 * before a code is sent.
 */
export default function SignUpScreen() {
  const signUp = useRequestSignUp();
  // Which terms are in force, and how old one has to be, are the backend's to say.
  const meta = useMeta();
  const details = useSignUpDetails({ askAge: true, minimumAge: meta.data?.minimumAge });
  const form = useForm({
    defaultValues: { email: '', password: '' },
    onSubmit: async ({ value }) => {
      if (!meta.data || !details.complete || !details.birthDate) {
        return; // said under the fields, or by the notice about the backend
      }
      try {
        await signUp.mutateAsync({
          email: value.email.trim(),
          password: value.password,
          birthDate: details.birthDate,
          termsVersion: meta.data.termsVersion,
        });
      } catch {
        return; // shown from signUp.error
      }
      router.push('/confirm-sign-up');
    },
  });
  const submit = () => {
    details.attempt();
    form.handleSubmit();
  };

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
            />
          )}
        </form.Field>
        <BirthDateField
          value={details.birth}
          onChange={details.setBirth}
          error={details.birthError}
          minimumAge={meta.data?.minimumAge}
        />
        <Agreement agreed={details.agreed} onChange={details.setAgreed} error={details.agreementError} />

        <ErrorNotice error={formError(signUp.error) ?? meta.error} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <SubmitButton submitting={submitting || meta.isPending} onPress={submit}>
              Email me a code
            </SubmitButton>
          )}
        </form.Subscribe>
      </View>
    </Screen>
  );
}
