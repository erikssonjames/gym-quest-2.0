import { useId } from 'react';
import { View } from 'react-native';

import { Input } from '@/ui/input';
import { Label } from '@/ui/label';
import { Text } from '@/ui/text';

/** The part of a TanStack Form field this component uses. Any text field of any form fits. */
type TextFieldBinding = {
  state: { value: string; meta: { errors: unknown[] } };
  handleChange: (value: string) => void;
  handleBlur: () => void;
};

type TextFieldProps = Omit<
  React.ComponentProps<typeof Input>,
  'value' | 'onChangeText' | 'onBlur' | 'ref'
> & {
  field: TextFieldBinding;
  label: string;
  /** Shown under the input while there is no error. */
  hint?: string;
  /** A message about this field from the backend, shown when the field's own checks pass. */
  serverError?: string;
};

/** A labelled text input bound to a form field, with its error or hint underneath. */
function TextField({ field, label, hint, serverError, ...input }: TextFieldProps) {
  const id = useId();
  const error = field.state.meta.errors.find((e): e is string => typeof e === 'string') ?? serverError;
  return (
    <View className="gap-2">
      <Label nativeID={id}>{label}</Label>
      <Input
        aria-labelledby={id}
        aria-label={label}
        aria-invalid={error ? true : undefined}
        value={field.state.value}
        onChangeText={field.handleChange}
        onBlur={field.handleBlur}
        {...input}
      />
      {error ? (
        <Text className="text-sm text-destructive">{error}</Text>
      ) : hint ? (
        <Text variant="muted">{hint}</Text>
      ) : null}
    </View>
  );
}

export { TextField };
