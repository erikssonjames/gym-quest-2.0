import { useForm } from '@tanstack/react-form';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { signOut, useMe, useUpdateProfile } from '@/auth/api';
import { validateDisplayName, validateUsername } from '@/auth/validation';
import { Button, ButtonText } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { TextField } from '@/ui/text-field';

/** Shown once, right after the first sign-in: the account needs a username before anything else. */
export default function OnboardingScreen() {
  const me = useMe();
  const update = useUpdateProfile();
  const form = useForm({
    defaultValues: { username: '', displayName: me.data?.displayName ?? '' },
    onSubmit: async ({ value }) => {
      const displayName = value.displayName.trim();
      // Saving the username opens the rest of the app through the route guards.
      await update
        .mutateAsync({ username: value.username.trim(), ...(displayName ? { displayName } : {}) })
        .catch(() => undefined);
    },
  });

  return (
    <Screen>
      <ScreenHeader
        title="Pick your name"
        subtitle="Other players find you by your username. You can change both later."
      />

      <View className="gap-4">
        <form.Field
          name="username"
          validators={{ onSubmit: ({ value }) => validateUsername(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Username"
              placeholder="iron_sam"
              hint="3 to 20 letters, digits or underscores."
              serverError={fieldError(update.error, 'username')}
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="username"
            />
          )}
        </form.Field>
        <form.Field
          name="displayName"
          validators={{ onSubmit: ({ value }) => validateDisplayName(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Display name (optional)"
              placeholder="Sam"
              hint="Shown next to your username."
              serverError={fieldError(update.error, 'displayName')}
              autoComplete="name"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(update.error)} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <SubmitButton submitting={submitting} onPress={() => form.handleSubmit()}>
              Continue
            </SubmitButton>
          )}
        </form.Subscribe>
      </View>

      <Button variant="ghost" onPress={() => signOut()}>
        <ButtonText>Sign out</ButtonText>
      </Button>
    </Screen>
  );
}
