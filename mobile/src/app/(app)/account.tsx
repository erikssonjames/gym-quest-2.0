import { useForm } from '@tanstack/react-form';
import { Link } from 'expo-router';
import { Fragment, useState } from 'react';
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
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Badge, BadgeText } from '@/ui/badge';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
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
      <ProfileSection user={user} />
      <SignInSection user={user} />
      <DevicesSection />
      <View className="gap-2">
        <Button variant="secondary" onPress={() => signOut()}>
          <ButtonIcon as={iconFor('signOut')} />
          <ButtonText>Sign out</ButtonText>
        </Button>
        <DeleteAccount />
      </View>
    </Screen>
  );
}

function ProfileSection({ user }: { user: Me }) {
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
    <Section label="Profile">
      <Card className="gap-4">
        <form.Field
          name="username"
          validators={{ onSubmit: ({ value }) => validateUsername(value) }}>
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

        <form.Subscribe selector={(state) => state.isSubmitting}>
          {(submitting) => (
            <SubmitButton submitting={submitting} onPress={() => form.handleSubmit()}>
              {update.isSuccess && !submitting ? 'Saved' : 'Save profile'}
            </SubmitButton>
          )}
        </form.Subscribe>
      </Card>
    </Section>
  );
}

function SignInSection({ user }: { user: Me }) {
  const providers = user.providers.map((provider) => (provider === 'GOOGLE' ? 'Google' : 'Apple'));
  return (
    <Section label="Sign-in">
      <Card size="flush">
        {user.email && (
          <>
            <View className="min-h-16 flex-row items-center gap-3 px-4 py-3">
              <IconTile name="email" />
              <View className="flex-1 gap-0.5">
                <Text variant="strong">{user.email}</Text>
                <Text variant="muted">
                  {providers.length > 0 ? `Email, ${providers.join(' and ')}` : 'Email'}
                </Text>
              </View>
            </View>
            <Divider />
          </>
        )}
        <View className="min-h-16 flex-row items-center gap-3 px-4 py-3">
          <IconTile name="password" />
          <View className="flex-1 gap-0.5">
            <Text variant="strong">Password</Text>
            <Text variant="muted">{user.hasPassword ? 'Set' : 'Not set'}</Text>
          </View>
          <Link href="/change-password" asChild>
            <Button variant="outline" size="sm">
              <ButtonText>{user.hasPassword ? 'Change' : 'Set'}</ButtonText>
            </Button>
          </Link>
        </View>
      </Card>
    </Section>
  );
}

function DevicesSection() {
  const sessions = useDeviceSessions();
  const revoke = useRevokeDeviceSession();

  return (
    <Section label="Devices">
      <ErrorNotice error={sessions.error ?? revoke.error} />
      <Card size="flush">
        {sessions.isPending && (
          <View className="min-h-16 justify-center px-4 py-3">
            <Text variant="muted">Loading…</Text>
          </View>
        )}
        {sessions.data?.map((session, index) => (
          <Fragment key={session.id}>
            {index > 0 && <Divider />}
            <View className="min-h-16 flex-row items-center gap-3 px-4 py-3">
              <IconTile name={session.platform === 'web' ? 'computer' : 'phone'} />
              <View className="flex-1 gap-0.5">
                <Text variant="strong">{describeDevice(session)}</Text>
                <Text variant="muted">
                  {formatDay(session.lastSeenAt)}
                  {session.appVersion ? ` · app ${session.appVersion}` : ''}
                </Text>
              </View>
              {session.current ? (
                <Badge variant="primary">
                  <BadgeText>This device</BadgeText>
                </Badge>
              ) : (
                <Button
                  variant="outline"
                  size="sm"
                  isDisabled={revoke.isPending}
                  onPress={() => revoke.mutate(session.id)}>
                  <ButtonText>Sign out</ButtonText>
                </Button>
              )}
            </View>
          </Fragment>
        ))}
      </Card>
    </Section>
  );
}

function DeleteAccount() {
  const [confirming, setConfirming] = useState(false);
  const remove = useDeleteAccount();
  const close = () => setConfirming(false);

  return (
    <>
      <Button variant="ghost" onPress={() => setConfirming(true)}>
        <ButtonIcon as={iconFor('delete')} className="text-destructive" />
        <ButtonText className="text-destructive">Delete account</ButtonText>
      </Button>

      <AlertDialog isOpen={confirming} onClose={close} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">Delete your account?</Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <Text className="text-muted-foreground">
              You are signed out on every device now. The account and everything in it is erased a
              few weeks later; the email we send has the exact date. Signing in before then cancels
              it.
            </Text>
          </AlertDialogBody>
          <ErrorNotice error={remove.error} />
          <AlertDialogFooter>
            <Button
              variant="secondary"
              className="flex-1"
              isDisabled={remove.isPending}
              onPress={close}>
              <ButtonText>Keep it</ButtonText>
            </Button>
            <SubmitButton
              variant="destructive"
              className="flex-1"
              submitting={remove.isPending}
              onPress={() => remove.mutate()}>
              Delete
            </SubmitButton>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}

const PLATFORM_NAMES: Record<string, string> = {
  ios: 'iPhone or iPad',
  android: 'Android',
  web: 'Web browser',
};

function describeDevice(session: DeviceSession): string {
  return (
    session.deviceName ?? (session.platform && PLATFORM_NAMES[session.platform]) ?? 'Unknown device'
  );
}

/** "Today", "Yesterday", then a short date, as the design system writes recent dates. */
function formatDay(iso: string): string {
  const then = new Date(iso);
  const days = Math.floor((startOfDay(new Date()) - startOfDay(then)) / 86_400_000);
  if (days <= 0) {
    return 'Today';
  }
  if (days === 1) {
    return 'Yesterday';
  }
  return then.toLocaleDateString(undefined, { day: 'numeric', month: 'short' });
}

function startOfDay(date: Date): number {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime();
}
