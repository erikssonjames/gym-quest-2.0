import { useRef, useState } from 'react';
import { Pressable, TextInput, View } from 'react-native';

import { tva } from '@gluestack-ui/utils/nativewind-utils';

import {
  FormControl,
  FormControlError,
  FormControlErrorText,
  FormControlLabel,
  FormControlLabelText,
} from '@/ui/form-control';
import { Text } from '@/ui/text';
import { fieldMessage, type FieldBinding } from '@/ui/text-field';

const CODE_LENGTH = 6;

const slotStyle = tva({
  base: 'h-13 flex-1 items-center justify-center rounded-md border border-input bg-card',
  variants: {
    active: { true: 'border-2 border-ring' },
    invalid: { true: 'border-destructive' },
  },
});

type CodeInputProps = {
  field: FieldBinding;
  label: string;
  /** A message about the code from the backend, shown when the field's own check passes. */
  serverError?: string;
  /** Called with the code once the last digit is in, so a form can submit without another tap. */
  onComplete?: (code: string) => void;
  autoFocus?: boolean;
};

/**
 * The six-digit code from an email, one box per digit.
 *
 * gluestack-ui has no one-time-code input, so this is built here in its style. One real text input
 * lies invisible over the boxes: typing, pasting and the phone's "code from Mail" suggestion all
 * work as in any field, and the boxes only draw what it holds.
 */
function CodeInput({ field, label, serverError, onComplete, autoFocus = false }: CodeInputProps) {
  const input = useRef<React.ComponentRef<typeof TextInput>>(null);
  const [focused, setFocused] = useState(false);
  const code = field.state.value;
  const error = fieldMessage(field, serverError);

  const change = (text: string) => {
    const digits = text.replace(/\D/g, '').slice(0, CODE_LENGTH);
    field.handleChange(digits);
    if (digits.length === CODE_LENGTH && digits !== code) {
      onComplete?.(digits);
    }
  };

  return (
    <FormControl isInvalid={Boolean(error)}>
      <FormControlLabel>
        <FormControlLabelText>{label}</FormControlLabelText>
      </FormControlLabel>
      <Pressable onPress={() => input.current?.focus()} className="flex-row gap-2">
        {Array.from({ length: CODE_LENGTH }, (_, index) => (
          <View
            key={index}
            className={slotStyle({
              // The box that the next digit goes into; the last one once the code is complete.
              active: focused && index === Math.min(code.length, CODE_LENGTH - 1),
              invalid: Boolean(error),
            })}>
            <Text variant="stat">{code[index] ?? ''}</Text>
          </View>
        ))}
        <TextInput
          ref={input}
          aria-label={label}
          value={code}
          onChangeText={change}
          onFocus={() => setFocused(true)}
          onBlur={() => {
            setFocused(false);
            field.handleBlur();
          }}
          autoFocus={autoFocus}
          keyboardType="number-pad"
          inputMode="numeric"
          autoComplete="one-time-code"
          textContentType="oneTimeCode"
          maxLength={CODE_LENGTH}
          caretHidden
          className="absolute inset-0 opacity-0"
        />
      </Pressable>
      {error && (
        <FormControlError>
          <FormControlErrorText>{error}</FormControlErrorText>
        </FormControlError>
      )}
    </FormControl>
  );
}

export { CodeInput };
