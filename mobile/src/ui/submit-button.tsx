import { Button, ButtonSpinner, ButtonText } from '@/ui/button';

type SubmitButtonProps = Omit<React.ComponentProps<typeof Button>, 'children'> & {
  /** The request is under way: the label gives way to a spinner and presses are ignored. */
  submitting: boolean;
  children: string;
};

/** The button that sends a form. */
function SubmitButton({ submitting, children, ...props }: SubmitButtonProps) {
  return (
    <Button isDisabled={submitting} aria-label={children} {...props}>
      {submitting ? <ButtonSpinner /> : <ButtonText>{children}</ButtonText>}
    </Button>
  );
}

export { SubmitButton };
