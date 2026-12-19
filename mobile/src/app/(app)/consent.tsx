import { View } from 'react-native';

import { ApiError } from '@/api/errors';
import { useMeta } from '@/api/meta';
import { signOut, useDeleteAccount, useMe } from '@/auth/api';
import { useGiveConsent } from '@/legal/api';
import { Agreement, BirthDateField, useSignUpDetails } from '@/legal/sign-up-details';
import { Alert, AlertIcon, AlertText } from '@/ui/alert';
import { iconFor } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';

/**
 * Shown before anything else to an account that has not said how old its owner is, or has not
 * agreed to the terms in force: one from before these were asked at sign-up, and every account
 * when the terms have changed. Somebody too young is told that the account cannot be used, and
 * offered the way to delete it.
 */
export default function ConsentScreen() {
  const me = useMe();
  const meta = useMeta();
  const consent = useGiveConsent();
  const remove = useDeleteAccount();
  const askAge = me.data?.ageConfirmed === false;
  const details = useSignUpDetails({ askAge, minimumAge: meta.data?.minimumAge });

  const tooYoung = consent.error instanceof ApiError && consent.error.code === 'too_young';
  const submit = () => {
    details.attempt();
    if (!meta.data || !details.complete) {
      return;
    }
    consent.mutate({ birthDate: details.birthDate, termsVersion: meta.data.termsVersion });
  };

  return (
    <Screen>
      <ScreenHeader
        title={askAge ? 'Before you go on' : 'The terms have changed'}
        subtitle={
          askAge
            ? 'HeroWeight now asks everybody two things: how old they are, and to agree to its terms.'
            : 'Read the new terms and agree to them to go on.'
        }
      />

      <View className="gap-4">
        {askAge && (
          <BirthDateField
            value={details.birth}
            onChange={details.setBirth}
            error={details.birthError}
            minimumAge={meta.data?.minimumAge}
          />
        )}
        <Agreement agreed={details.agreed} onChange={details.setAgreed} error={details.agreementError} />

        <ErrorNotice error={consent.error ?? meta.error} />

        <SubmitButton submitting={consent.isPending || meta.isPending} onPress={submit}>
          Continue
        </SubmitButton>
      </View>

      {tooYoung && (
        <View className="gap-3">
          <Alert>
            <AlertIcon as={iconFor('note')} />
            <AlertText>
              This account cannot be used. You can delete it now, with everything in it, and come back
              when you are old enough.
            </AlertText>
          </Alert>
          <ErrorNotice error={remove.error} />
          <SubmitButton variant="destructive" submitting={remove.isPending} onPress={() => remove.mutate()}>
            Delete this account
          </SubmitButton>
        </View>
      )}

      <Button variant="ghost" onPress={() => signOut()}>
        <ButtonText>Sign out</ButtonText>
      </Button>
    </Screen>
  );
}
