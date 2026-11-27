import { useForm } from '@tanstack/react-form';
import { router } from 'expo-router';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import { useChangePassword, useMe } from '@/auth/api';
import { validateNewPassword, validateRequired } from '@/auth/validation';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { TextField } from '@/ui/text-field';

/** Changes the password, or sets a first one on an account that so far only signs in with Google or Apple. */
export default function ChangePasswordScreen() {
  const me = useMe();
  const hasPassword = me.data?.hasPassword ?? true;
  const change = useChangePassword();
  const form = useForm({
    defaultValues: { currentPassword: '', newPassword: '' },
    onSubmit: async ({ value }) => {
      try {
        await change.mutateAsync({
          newPassword: value.newPassword,
          ...(hasPassword ? { currentPassword: value.currentPassword } : {}),
        });
      } catch {
        return; // shown from change.error
      }
      if (router.canGoBack()) {
        router.back();
      } else {
        router.replace('/account');
      }
    },
  });

  return (
    <Screen>
      <ScreenHeader
        title={hasPassword ? 'Change password' : 'Set a password'}
        subtitle="Saving signs out your other devices."
        backTo="/account"
      />

      <View className="gap-4">
        {hasPassword && (
          <form.Field
            name="currentPassword"
            validators={{ onSubmit: ({ value }) => validateRequired(value) }}>
            {(field) => (
              <TextField
                field={field}
                label="Current password"
                secure
                serverError={fieldError(change.error, 'currentPassword')}
                autoCapitalize="none"
                autoComplete="current-password"
                textContentType="password"
              />
            )}
          </form.Field>
        )}
        <form.Field
          name="newPassword"
          validators={{ onSubmit: ({ value }) => validateNewPassword(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="New password"
              secure
              hint="At least 8 characters."
              serverError={fieldError(change.error, 'newPassword')}
              autoCapitalize="none"
              autoComplete="new-password"
              textContentType="newPassword"
              onSubmitEditing={() => form.handleSubmit()}
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(change.error)} />

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <SubmitButton submitting={submitting} onPress={() => form.handleSubmit()}>
              Save password
            </SubmitButton>
          )}
        </form.Subscribe>
      </View>
    </Screen>
  );
}
