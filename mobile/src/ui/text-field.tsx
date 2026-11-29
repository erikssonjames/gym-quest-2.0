import { useState } from 'react';
import { useCSSVariable } from 'uniwind';

import { iconFor } from '@/ui/app-icon';
import {
  FormControl,
  FormControlError,
  FormControlErrorText,
  FormControlHelper,
  FormControlHelperText,
  FormControlLabel,
  FormControlLabelText,
} from '@/ui/form-control';
import { Input, InputField, InputIcon, InputSlot } from '@/ui/input';

/** The part of a TanStack Form field these components use. Any text field of any form fits. */
export type FieldBinding = {
  state: { value: string; meta: { errors: unknown[] } };
  handleChange: (value: string) => void;
  handleBlur: () => void;
};

/** The message to show under a field: its own check's, else the backend's. */
export function fieldMessage(field: FieldBinding, serverError?: string): string | undefined {
  return field.state.meta.errors.find((e): e is string => typeof e === 'string') ?? serverError;
}

type TextFieldProps = Omit<
  React.ComponentProps<typeof InputField>,
  'value' | 'onChangeText' | 'onBlur' | 'ref' | 'secureTextEntry'
> & {
  field: FieldBinding;
  label: string;
  /** Shown under the input while there is no error. */
  hint?: string;
  /** A message about this field from the backend, shown when the field's own checks pass. */
  serverError?: string;
  /** A password: the text is hidden, with a button to show it. */
  secure?: boolean;
};

/**
 * A labelled text input bound to a form field, with its error or hint underneath. With `multiline`
 * it is a box of a few lines, for a paragraph of the person's own words.
 */
function TextField({ field, label, hint, serverError, secure = false, ...input }: TextFieldProps) {
  const [shown, setShown] = useState(false);
  const error = fieldMessage(field, serverError);
  // A placeholder is an example of the value, in the metadata colour, so it never reads as typed text.
  const placeholderColor = useCSSVariable('--color-muted-foreground');

  return (
    <FormControl isInvalid={Boolean(error)}>
      <FormControlLabel>
        <FormControlLabelText>{label}</FormControlLabelText>
      </FormControlLabel>
      <Input className={input.multiline ? 'h-28 items-start py-3' : undefined}>
        <InputField
          aria-label={label}
          textAlignVertical={input.multiline ? 'top' : undefined}
          placeholderTextColor={typeof placeholderColor === 'string' ? placeholderColor : undefined}
          value={field.state.value}
          onChangeText={field.handleChange}
          onBlur={field.handleBlur}
          secureTextEntry={secure && !shown}
          {...input}
        />
        {secure && (
          <InputSlot
            onPress={() => setShown((value) => !value)}
            aria-label={shown ? 'Hide password' : 'Show password'}
            className="h-full pl-2">
            <InputIcon as={iconFor(shown ? 'hidePassword' : 'showPassword')} />
          </InputSlot>
        )}
      </Input>
      {error ? (
        <FormControlError>
          <FormControlErrorText>{error}</FormControlErrorText>
        </FormControlError>
      ) : hint ? (
        <FormControlHelper>
          <FormControlHelperText>{hint}</FormControlHelperText>
        </FormControlHelper>
      ) : null}
    </FormControl>
  );
}

export { TextField };
