import { useLocalSearchParams, type Href } from 'expo-router';
import { Fragment, useState } from 'react';

import { formatCount } from '@/lib/format';
import { boardVideoKey } from '@/media/video-drafts';
import { VideoPanel } from '@/media/video-panel';
import { VideoProof } from '@/media/video-proof';
import {
  refreshLeaderboards,
  submitRecordVideo,
  useLeaderboard,
  useLeaderboards,
  type Division,
  type LeaderboardEntry,
  type LeaderboardSummary,
} from '@/records/api';
import {
  canHandIn,
  DIVISIONS,
  entryView,
  formatAmount,
  rankedBy,
  recordView,
} from '@/records/labels';
import { PlayerAvatar } from '@/social/player-avatar';
import { useExerciseLookup } from '@/training/api';
import type { Exercise } from '@/training/workout';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { LeaderboardRow, RecordRow } from '@/ui/game/rows';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { Segmented } from '@/ui/segmented';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * One leaderboard: the ranking, what a video has to show to get on it, and the player's own set
 * with the way to hand in a video of it. The ranking is for everybody to read, also for a player
 * who is left out of it. It opens in the player's own division and can
 * be switched to the other, and each place opens the video it rests on. A player's place is their best accepted set, so handing in is only
 * offered for a set that beats it.
 */
export default function LeaderboardScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const overview = useLeaderboards();
  const exercise = useExerciseLookup();
  // Which division's ranking is shown. Until the player picks one, their own.
  const [shown, setShown] = useState<Division>();
  const division = shown ?? overview.data?.division ?? 'OPEN';
  const table = useLeaderboard(id, division);

  if (!table.data) {
    return table.isError ? (
      <ErrorState error={table.error} onRetry={() => table.refetch()} />
    ) : (
      <Loading label="Loading the leaderboard" />
    );
  }
  const { board, entries, mine, players } = table.data;
  const known = exercise(board.exerciseId);
  const leftOut = overview.data?.leftOut ?? false;
  // The reader's own place, when it is below the ones listed.
  const below = mine && !entries.some((entry) => entry.me) ? mine : undefined;

  return (
    <Screen>
      <ScreenHeader
        title={known?.name ?? 'Leaderboard'}
        subtitle={rankedBy(board.measure)}
        backTo="/leaderboards"
      />

      <Section label="Ranking" icon="leaderboard" tone="record">
        <Segmented label="Division" options={DIVISIONS} value={division} onChange={setShown} />
        <Card size="flush">
          {entries.length === 0 && (
            <EmptyState
              icon="leaderboard"
              title="Nobody yet"
              line={
                leftOut
                  ? 'No video was accepted for this board yet.'
                  : 'Hand in a video of your best set to be the first.'
              }
            />
          )}
          {entries.map((entry, index) => (
            <Fragment key={entry.userId}>
              {index > 0 && <Divider />}
              <LeaderboardRow
                {...entryView(entry, board.measure)}
                face={faceOf(entry)}
                href={videoOf(board.id, entry)}
              />
            </Fragment>
          ))}
          {below && (
            <>
              <Divider />
              <LeaderboardRow
                {...entryView(below, board.measure)}
                face={faceOf(below)}
                href={videoOf(board.id, below)}
              />
            </>
          )}
        </Card>
        {players > 0 && (
          <Text variant="muted" className="px-1">
            {formatCount(players, 'player')} on this board. A place opens the video it rests on.
          </Text>
        )}
      </Section>

      <Section label="What the video has to show">
        <Card>
          <NoteList
            notes={[
              board.standard,
              ...(board.measure === 'SECONDS'
                ? ['The video has to run at least as long as the hold.']
                : []),
              'A reviewer watches the video and accepts it or turns it down.',
              'Once it is accepted, everybody who reads this board can watch it.',
            ]}
          />
        </Card>
      </Section>

      <YourSet board={board} exercise={known} leftOut={leftOut} />
    </Screen>
  );
}

function faceOf(entry: LeaderboardEntry) {
  return <PlayerAvatar player={{ id: entry.userId, face: entry.face }} size={36} />;
}

/** The screen that plays the video a place rests on. */
function videoOf(boardId: string, entry: LeaderboardEntry): Href {
  return {
    pathname: '/record-video',
    params: { board: boardId, submission: entry.submissionId, player: entry.userId },
  };
}

type YourSetProps = {
  board: LeaderboardSummary;
  exercise: Exercise | undefined;
  /** A sanction leaves the player out of leaderboards. */
  leftOut: boolean;
};

/**
 * The player's side of a board: the set they can hand in, which is their personal record by the
 * board's measure, and the video for it. While a video waits for a reviewer it is shown instead,
 * and a player who has nothing new to hand in is told what would be.
 */
function YourSet({ board, exercise, leftOut }: YourSetProps) {
  const best = board.personalBest;
  const kind = exercise?.kind ?? 'WEIGHTS';

  if (leftOut) {
    return (
      <Section label="Your set">
        <Card>
          <NoteList notes={[
              'A reviewer left you out of leaderboards, so you cannot hand in a video. Account standing on Profile says why.',
            ]} />
        </Card>
      </Section>
    );
  }
  if (board.submission?.status === 'PENDING') {
    return (
      <Section label="Your video">
        <Card>
          <VideoPanel videoId={board.submission.videoId} />
          <NoteList
            notes={[
              `Your ${formatAmount(board.measure, board.submission.value)} is waiting for a reviewer.`,
            ]}
          />
        </Card>
      </Section>
    );
  }
  if (!best) {
    return (
      <Section label="Your set">
        <Card>
          <NoteList
            notes={['Log this exercise in a session. Your best set of it can then be handed in.']}
          />
        </Card>
      </Section>
    );
  }

  const open = canHandIn(board, leftOut);
  return (
    <>
      <Section label="Your set">
        <Card size="flush">
          <RecordRow {...recordView(best, kind)} title="Your best set" />
        </Card>
        {!open && (
          <Text variant="muted" className="px-1">
            It is on the board. Beat it in a session to hand in another.
          </Text>
        )}
      </Section>
      {open && (
        <VideoProof
          draftKey={boardVideoKey(board.id)}
          turnedDown={
            board.submission?.status === 'REJECTED' ? { note: board.submission.note } : undefined
          }
          onHandIn={async (draft) => {
            await submitRecordVideo(board.id, draft.submissionId, best.workoutId, draft.videoId);
            await refreshLeaderboards();
          }}
        />
      )}
    </>
  );
}
