import { useForm } from '@tanstack/react-form';
import { Link } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { fieldError, formError } from '@/api/errors';
import {
  signOut,
  useDeleteAccount,
  useDeviceSessions,
  useMe,
  useRevokeDeviceSession,
  useUpdateProfile,
  type DeviceSession,
  type Me,
} from '@/auth/api';
import { validateDisplayName, validateUsername } from '@/auth/validation';
import { Button } from '@/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

export default function AccountScreen() {
  const me = useMe();
  if (!me.data) {
    return null; // the layout above only renders this screen once the account has loaded
  }
  const user = me.data;

  return (
    <Screen>
      <ScreenHeader title="Account" backTo="/" />
      <ProfileCard user={user} />
      <SignInCard user={user} />
      <DevicesCard />
      <Button variant="secondary" onPress={() => signOut()}>
        <Text>Sign out</Text>
      </Button>
      <DeleteAccountCard />
    </Screen>
  );
}

function ProfileCard({ user }: { user: Me }) {
  const update = useUpdateProfile();
  const form = useForm({
    defaultValues: { username: user.username ?? '', displayName: user.displayName ?? '' },
    onSubmit: async ({ value }) => {
      const displayName = value.displayName.trim();
      await update
        .mutateAsync({ username: value.username.trim(), ...(displayName ? { displayName } : {}) })
        .catch(() => undefined);
    },
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle>Profile</CardTitle>
      </CardHeader>
      <CardContent className="gap-4">
        <form.Field name="username" validators={{ onSubmit: ({ value }) => validateUsername(value) }}>
          {(field) => (
            <TextField
              field={field}
              label="Username"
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
              label="Display name"
              serverError={fieldError(update.error, 'displayName')}
              autoComplete="name"
            />
          )}
        </form.Field>

        <ErrorNotice error={formError(update.error)} />
        {update.isSuccess && <Text variant="muted">Saved.</Text>}

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <Button disabled={submitting} onPress={() => form.handleSubmit()}>
              <Text>{submitting ? 'Saving…' : 'Save profile'}</Text>
            </Button>
          )}
        </form.Subscribe>
      </CardContent>
    </Card>
  );
}

function SignInCard({ user }: { user: Me }) {
  const providers = user.providers.map((provider) => (provider === 'GOOGLE' ? 'Google' : 'Apple'));
  return (
    <Card>
      <CardHeader>
        <CardTitle>Sign-in</CardTitle>
        {user.email && (
          <CardDescription>
            {user.email} · {user.emailVerified ? 'confirmed' : 'not confirmed yet'}
          </CardDescription>
        )}
      </CardHeader>
      <CardContent className="gap-3">
        {providers.length > 0 && <Text variant="muted">Also signs in with {providers.join(' and ')}.</Text>}
        {user.email && !user.emailVerified && (
          <Link href="/verify-email" asChild>
            <Button>
              <Text>Confirm your email</Text>
            </Button>
          </Link>
        )}
        <Link href="/change-password" asChild>
          <Button variant="secondary">
            <Text>{user.hasPassword ? 'Change password' : 'Set a password'}</Text>
          </Button>
        </Link>
      </CardContent>
    </Card>
  );
}

function DevicesCard() {
  const sessions = useDeviceSessions();
  const revoke = useRevokeDeviceSession();

  return (
    <Card>
      <CardHeader>
        <CardTitle>Devices</CardTitle>
        <CardDescription>Where your account is signed in.</CardDescription>
      </CardHeader>
      <CardContent className="gap-4">
        {sessions.isPending && <Text variant="muted">Loading…</Text>}
        <ErrorNotice error={sessions.error ?? revoke.error} />
        {sessions.data?.map((session) => (
          <View key={session.id} className="flex-row items-center justify-between gap-3">
            <View className="flex-1 gap-1">
              <Text className="text-sm font-medium">
                {describeDevice(session)}
                {session.current ? ' · this device' : ''}
              </Text>
              <Text variant="muted" className="text-xs">
                Last used {formatDay(session.lastSeenAt)}
                {session.appVersion ? ` · app ${session.appVersion}` : ''}
              </Text>
            </View>
            {!session.current && (
              <Button
                variant="outline"
                size="sm"
                disabled={revoke.isPending}
                onPress={() => revoke.mutate(session.id)}>
                <Text>Sign out</Text>
              </Button>
            )}
          </View>
        ))}
      </CardContent>
    </Card>
  );
}

function DeleteAccountCard() {
  const [confirming, setConfirming] = useState(false);
  const remove = useDeleteAccount();

  return (
    <Card>
      <CardHeader>
        <CardTitle>Delete account</CardTitle>
        <CardDescription>
          {confirming
            ? 'This signs you out on every device now. The account and everything in it is erased a few weeks later; the email we send you has the exact date. Signing in before then cancels the deletion.'
            : 'Remove your account and everything in it.'}
        </CardDescription>
      </CardHeader>
      <CardContent className="gap-3">
        <ErrorNotice error={remove.error} />
        {confirming ? (
          <>
            <Button variant="destructive" disabled={remove.isPending} onPress={() => remove.mutate()}>
              <Text>{remove.isPending ? 'Deleting…' : 'Delete my account'}</Text>
            </Button>
            <Button variant="ghost" disabled={remove.isPending} onPress={() => setConfirming(false)}>
              <Text>Keep my account</Text>
            </Button>
          </>
        ) : (
          <Button variant="outline" onPress={() => setConfirming(true)}>
            <Text>Delete account…</Text>
          </Button>
        )}
      </CardContent>
    </Card>
  );
}

const PLATFORM_NAMES: Record<string, string> = { ios: 'iPhone or iPad', android: 'Android', web: 'Web browser' };

function describeDevice(session: DeviceSession): string {
  return session.deviceName ?? (session.platform && PLATFORM_NAMES[session.platform]) ?? 'Unknown device';
}

function formatDay(iso: string): string {
  return new Date(iso).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
}
