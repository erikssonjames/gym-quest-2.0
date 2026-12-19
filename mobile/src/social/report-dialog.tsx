import { useForm } from '@tanstack/react-form';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { newId } from '@/lib/ids';
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { AppIcon } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { ErrorNotice } from '@/ui/error-notice';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

import { report, type ReportReason, type ReportRequest } from './api';
import { REPORT_REASONS } from './labels';

type ReportDialogProps = {
  /** What is reported, or null while nothing is. */
  subject: { kind: ReportRequest['subject']; id: string } | null;
  onClose: () => void;
};

const THING: Record<ReportRequest['subject'], string> = {
  POST: 'post',
  COMMENT: 'comment',
  PLAYER: 'player',
};

/**
 * Reports a post, a comment or a player to the reviewers: a reason out of a few, and a line of
 * the reporter's own if they want. It forgets everything each time it opens.
 */
function ReportDialog({ subject, onClose }: ReportDialogProps) {
  return (
    <AlertDialog isOpen={subject !== null} onClose={onClose} size="md">
      <AlertDialogBackdrop />
      {subject && <ReportForm subject={subject} onClose={onClose} />}
    </AlertDialog>
  );
}

function ReportForm({
  subject,
  onClose,
}: {
  subject: NonNullable<ReportDialogProps['subject']>;
  onClose: () => void;
}) {
  const [reason, setReason] = useState<ReportReason>('SPAM');
  // The phone names the report once, so pressing twice reports once.
  const [reportId] = useState(() => newId());
  const send = useMutation({
    mutationFn: (note: string) =>
      report(reportId, {
        subject: subject.kind,
        subjectId: subject.id,
        reason,
        note: note || undefined,
      }),
  });
  const form = useForm({
    defaultValues: { note: '' },
    onSubmit: ({ value }) => send.mutate(value.note.trim()),
  });

  if (send.isSuccess) {
    return (
      <AlertDialogContent>
        <AlertDialogHeader>
          <Text variant="heading">Reported</Text>
        </AlertDialogHeader>
        <AlertDialogBody>
          <Text className="text-muted-foreground">
            A reviewer will look at it. You read how it went in your notifications.
          </Text>
        </AlertDialogBody>
        <AlertDialogFooter>
          <Button className="flex-1" onPress={onClose}>
            <ButtonText>Done</ButtonText>
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    );
  }

  return (
    <AlertDialogContent>
      <AlertDialogHeader>
        <Text variant="heading">Report this {THING[subject.kind]}?</Text>
      </AlertDialogHeader>
      <AlertDialogBody>
        <View className="gap-4">
          <View accessibilityRole="radiogroup" accessibilityLabel="Reason" className="gap-1">
            {REPORT_REASONS.map((option) => {
              const chosen = option.value === reason;
              return (
                <Pressable
                  key={option.value}
                  accessibilityRole="radio"
                  accessibilityState={{ checked: chosen }}
                  onPress={() => setReason(option.value)}
                  className={`h-11 flex-row items-center justify-between rounded-md px-3 active:opacity-80 ${chosen ? 'bg-primary-soft' : 'bg-secondary'}`}>
                  <Text variant="strong" className={chosen ? 'text-primary' : undefined}>
                    {option.label}
                  </Text>
                  {chosen && <AppIcon name="done" className="text-primary" />}
                </Pressable>
              );
            })}
          </View>
          <form.Field name="note">
            {(field) => (
              <TextField
                field={field}
                label="Anything to add"
                hint="A reviewer reads this."
                maxLength={500}
                multiline
              />
            )}
          </form.Field>
          <ErrorNotice error={send.error} />
        </View>
      </AlertDialogBody>
      <AlertDialogFooter>
        <Button variant="secondary" className="flex-1" onPress={onClose}>
          <ButtonText>Cancel</ButtonText>
        </Button>
        <SubmitButton
          variant="destructive"
          className="flex-1"
          submitting={send.isPending}
          onPress={() => form.handleSubmit()}>
          Report
        </SubmitButton>
      </AlertDialogFooter>
    </AlertDialogContent>
  );
}

export { ReportDialog };
