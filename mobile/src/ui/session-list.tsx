import { Fragment } from 'react';
import { View } from 'react-native';

import { Divider } from '@/ui/divider';
import { SessionRow } from '@/ui/game/rows';
import { EmptyState } from '@/ui/states';
import { Text } from '@/ui/text';

/** One finished workout, in plain values. */
type Session = {
  id: string;
  name?: string;
  finishedAt: string;
  setCount: number;
  volumeKg: number;
  /** Saved on this phone, not yet on the backend. */
  waiting: boolean;
  /** What the session paid. Left out while nothing has been paid for it. */
  xp?: number;
  /** Its XP is held for a review. */
  held?: boolean;
};

type SessionListProps = {
  sessions: Session[];
  /** The history is still being asked for, and there is nothing to show meanwhile. */
  loading: boolean;
  /** Rows that follow the sessions inside the same card, each after a divider. */
  children?: React.ReactNode;
};

/**
 * The inside of a list card of finished workouts: a row per session that opens it, a line while
 * loading, or the empty state. Put it in a `Card size="flush"`.
 */
function SessionList({ sessions, loading, children }: SessionListProps) {
  if (sessions.length === 0) {
    return loading ? (
      <View className="min-h-16 justify-center px-4 py-3">
        <Text variant="muted">Loading…</Text>
      </View>
    ) : (
      <EmptyState icon="session" title="No sessions yet" line="Workouts you finish show up here." />
    );
  }
  return (
    <>
      {sessions.map((session, index) => (
        <Fragment key={session.id}>
          {index > 0 && <Divider />}
          <SessionRow
            href={{ pathname: '/sessions/[id]', params: { id: session.id } }}
            name={session.name}
            endedAt={session.finishedAt}
            sets={session.setCount}
            volumeKg={session.volumeKg}
            waiting={session.waiting}
            xp={session.xp}
            held={session.held}
          />
        </Fragment>
      ))}
      {children}
    </>
  );
}

export { SessionList };
