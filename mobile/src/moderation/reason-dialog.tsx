import { useForm } from '@tanstack/react-form';
import { View } from 'react-native';

import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { Button, ButtonText } from '@/ui/button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

type ReasonDialogProps = {
  isOpen: boolean;
  title: string;
  /** What confirming does, in a sentence or two. */
  body: string;
  /** What the text is: `Reason`, `Answer to the player`. */
  fieldLabel: string;
  /** One line under the field: who reads the text. */
  hint?: string;
  /** Confirming without any text is refused. */
  required?: boolean;
  confirmLabel: string;
  /** The confirm button warns: what it does cannot be undone, or takes something from a player. */
  destructive?: boolean;
  onConfirm: (text: string) => void;
  onClose: () => void;
};

/**
 * Asks a reviewer to confirm something and to write down why. The words go to the backend with
 * the decision. It forgets what was typed every time it opens.
 */
function ReasonDialog(props: ReasonDialogProps) {
  return (
    <AlertDialog isOpen={props.isOpen} onClose={props.onClose} size="md">
      <AlertDialogBackdrop />
      {/* Mounted with the dialog, so every opening starts with an empty field. */}
      {props.isOpen && <ReasonForm {...props} />}
    </AlertDialog>
  );
}

function ReasonForm({
  title,
  body,
  fieldLabel,
  hint,
  required = false,
  confirmLabel,
  destructive = false,
  onConfirm,
  onClose,
}: ReasonDialogProps) {
  const form = useForm({
    defaultValues: { text: '' },
    onSubmit: ({ value }) => onConfirm(value.text.trim()),
  });
  return (
    <AlertDialogContent>
      <AlertDialogHeader>
        <Text variant="heading">{title}</Text>
      </AlertDialogHeader>
      <AlertDialogBody>
        <View className="gap-4">
          <Text className="text-muted-foreground">{body}</Text>
          <form.Field
            name="text"
            validators={{
              onSubmit: ({ value }) =>
                required && value.trim().length === 0 ? 'Write a few words.' : undefined,
            }}>
            {(field) => (
              <TextField
                field={field}
                label={fieldLabel}
                hint={hint}
                maxLength={500}
                multiline
              />
            )}
          </form.Field>
        </View>
      </AlertDialogBody>
      <AlertDialogFooter>
        <Button variant="secondary" className="flex-1" onPress={onClose}>
          <ButtonText>Cancel</ButtonText>
        </Button>
        <Button
          variant={destructive ? 'destructive' : 'default'}
          className="flex-1"
          onPress={() => form.handleSubmit()}>
          <ButtonText>{confirmLabel}</ButtonText>
        </Button>
      </AlertDialogFooter>
    </AlertDialogContent>
  );
}

export { ReasonDialog };
