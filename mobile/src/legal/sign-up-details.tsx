import { useState } from 'react';
import { View } from 'react-native';
import { useCSSVariable } from 'uniwind';

import { CheckRow } from '@/ui/check-row';
import {
  FormControl,
  FormControlError,
  FormControlErrorText,
  FormControlHelper,
  FormControlHelperText,
  FormControlLabel,
  FormControlLabelText,
} from '@/ui/form-control';
import { Input, InputField } from '@/ui/input';
import { Text } from '@/ui/text';

import { NO_BIRTH_DATE, toIsoDate, validateBirthDate, type BirthDateParts } from './birth-date';
import { openLegal } from './links';

/**
 * What somebody says before they have an account, besides their address: how old they are, and
 * that they agree to the terms. Sign-up asks both; an account from before they were asked is
 * asked on its way in (the consent screen).
 *
 * Nothing is complained about until the person has tried to go on once (`attempt`).
 */
export function useSignUpDetails(options: { askAge: boolean; minimumAge: number | undefined }) {
  const [birth, setBirth] = useState<BirthDateParts>(NO_BIRTH_DATE);
  const [agreed, setAgreed] = useState(false);
  const [attempted, setAttempted] = useState(false);

  const birthProblem =
    options.askAge && options.minimumAge !== undefined
      ? validateBirthDate(birth, options.minimumAge)
      : undefined;
  return {
    birth,
    setBirth,
    agreed,
    setAgreed,
    /** Call when the person presses the button. From then on what is missing is said. */
    attempt: () => setAttempted(true),
    birthError: attempted ? birthProblem : undefined,
    agreementError: attempted && !agreed ? 'Agree to the terms to continue' : undefined,
    /** Everything is in order, as far as the phone can tell. */
    complete: agreed && !birthProblem,
    /** The date for the backend, or undefined when none was asked for. */
    birthDate: options.askAge ? toIsoDate(birth) : undefined,
  };
}

type BirthDateFieldProps = {
  value: BirthDateParts;
  onChange: (value: BirthDateParts) => void;
  error?: string;
  minimumAge?: number;
};

const digits = (text: string) => text.replace(/\D/g, '');

/** A date of birth as day, month and year: three short number fields, in that order. */
export function BirthDateField({ value, onChange, error, minimumAge }: BirthDateFieldProps) {
  const placeholderColor = useCSSVariable('--color-muted-foreground');
  const placeholder = typeof placeholderColor === 'string' ? placeholderColor : undefined;
  return (
    <FormControl isInvalid={Boolean(error)}>
      <FormControlLabel>
        <FormControlLabelText>Date of birth</FormControlLabelText>
      </FormControlLabel>
      <View className="flex-row gap-3">
        <Input className="flex-1">
          <InputField
            aria-label="Day of birth"
            placeholder="Day"
            placeholderTextColor={placeholder}
            keyboardType="number-pad"
            maxLength={2}
            value={value.day}
            onChangeText={(day) => onChange({ ...value, day: digits(day) })}
          />
        </Input>
        <Input className="flex-1">
          <InputField
            aria-label="Month of birth"
            placeholder="Month"
            placeholderTextColor={placeholder}
            keyboardType="number-pad"
            maxLength={2}
            value={value.month}
            onChangeText={(month) => onChange({ ...value, month: digits(month) })}
          />
        </Input>
        <Input className="flex-[1.4]">
          <InputField
            aria-label="Year of birth"
            placeholder="Year"
            placeholderTextColor={placeholder}
            keyboardType="number-pad"
            maxLength={4}
            value={value.year}
            onChangeText={(year) => onChange({ ...value, year: digits(year) })}
          />
        </Input>
      </View>
      {error ? (
        <FormControlError>
          <FormControlErrorText>{error}</FormControlErrorText>
        </FormControlError>
      ) : (
        <FormControlHelper>
          <FormControlHelperText>
            {minimumAge
              ? `HeroWeight is for people who are ${minimumAge} or older. We check the date and do not keep it.`
              : 'We check the date and do not keep it.'}
          </FormControlHelperText>
        </FormControlHelper>
      )}
    </FormControl>
  );
}

type AgreementProps = {
  agreed: boolean;
  onChange: (agreed: boolean) => void;
  error?: string;
};

/** Agreeing to the terms, with the terms and the privacy policy one tap away. */
export function Agreement({ agreed, onChange, error }: AgreementProps) {
  return (
    <CheckRow checked={agreed} onChange={onChange} label="I agree to the terms of use" error={error}>
      <Text>
        I agree to the{' '}
        <Text accessibilityRole="link" className="text-primary underline" onPress={() => openLegal('terms')}>
          terms of use
        </Text>{' '}
        and have read the{' '}
        <Text accessibilityRole="link" className="text-primary underline" onPress={() => openLegal('privacy')}>
          privacy policy
        </Text>
        .
      </Text>
    </CheckRow>
  );
}
