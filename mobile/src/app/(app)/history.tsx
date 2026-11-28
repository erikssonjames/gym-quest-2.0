import { useSessions } from '@/training/sessions';
import { Card } from '@/ui/card';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SessionList } from '@/ui/session-list';
import { ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';

/** Every finished workout, newest first. Older ones are fetched a page at a time. */
export default function HistoryScreen() {
  const { sessions, history } = useSessions();

  if (history.isError && sessions.length === 0) {
    return <ErrorState error={history.error} onRetry={() => history.refetch()} />;
  }

  return (
    <Screen>
      <ScreenHeader title="Sessions" backTo="/" />
      <Card size="flush">
        <SessionList sessions={sessions} loading={history.isPending} />
      </Card>
      {history.hasNextPage && (
        <SubmitButton
          variant="secondary"
          submitting={history.isFetchingNextPage}
          onPress={() => history.fetchNextPage()}>
          Show older sessions
        </SubmitButton>
      )}
    </Screen>
  );
}
