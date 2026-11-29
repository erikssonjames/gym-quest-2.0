import { useLocalSearchParams } from 'expo-router';

import { useRecordVideo } from '@/records/api';
import { usePlayerPage } from '@/social/api';
import { playerName, playerStanding } from '@/social/labels';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { VideoPlayer } from '@/ui/video-player';

/**
 * The video a place on a leaderboard rests on. Anybody who can read the board can watch it: a
 * place others can check is worth more than one they have to believe. Under it are the ways to
 * the board and to the player.
 */
export default function RecordVideoScreen() {
  const { board, submission, player } = useLocalSearchParams<{
    board: string;
    submission: string;
    player?: string;
  }>();
  const video = useRecordVideo(board, submission);
  const who = usePlayerPage(player ?? '', Boolean(player));

  if (!video.data) {
    return video.isError ? (
      <ErrorState error={video.error} onRetry={() => video.refetch()} />
    ) : (
      <Loading label="Loading the video" />
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title="Leaderboard video"
        subtitle="The set as a reviewer saw it."
        backTo={{ pathname: '/leaderboards/[id]', params: { id: board } }}
      />

      <Card>
        <VideoPlayer uri={video.data.playbackUrl} label="Video of the set" />
        <NoteList notes={['A reviewer accepted this video for the leaderboard.']} />
      </Card>

      <Section label="More">
        <Card size="flush">
          <ListRow
            href={{ pathname: '/leaderboards/[id]', params: { id: board } }}
            leading={<IconTile name="leaderboard" />}
            title="The leaderboard"
            subtitle="Its standard and its ranking"
          />
          {player && who.data && (
            <>
              <Divider />
              <ListRow
                href={{ pathname: '/players/[id]', params: { id: player } }}
                leading={<IconTile name="profile" />}
                title={playerName(who.data)}
                subtitle={playerStanding(who.data)}
              />
            </>
          )}
        </Card>
      </Section>
    </Screen>
  );
}
