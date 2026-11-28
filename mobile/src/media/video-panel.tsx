import { View } from 'react-native';

import { ErrorNotice } from '@/ui/error-notice';
import { NoteList } from '@/ui/note-list';
import { Text } from '@/ui/text';
import { VideoPlayer } from '@/ui/video-player';

import { useVideo } from './api';
import { describeVideo, videoStanding } from './labels';

/**
 * One video by its id, as its owner or a reviewer sees it: the player once there is something to
 * play, with a line about the file under it, and a sentence about where the video stands until
 * then. It goes inside a `Card`. While the video is being checked it keeps itself up to date.
 */
function VideoPanel({ videoId }: { videoId: string }) {
  const video = useVideo(videoId);

  if (video.data === undefined) {
    return video.isError ? <ErrorNotice error={video.error} /> : <Text variant="muted">Loading the video…</Text>;
  }
  const standing = videoStanding(video.data);
  if (video.data === null || !video.data.playbackUrl) {
    return <NoteList notes={[standing ?? 'This video cannot be played right now.']} />;
  }
  return (
    <View className="gap-2">
      <VideoPlayer
        // A new address is a new video to the player, so it does not restart on every refresh.
        key={video.data.id}
        uri={video.data.playbackUrl}
        width={video.data.width}
        height={video.data.height}
        label="Video"
      />
      <Text variant="muted">{describeVideo(video.data)}</Text>
    </View>
  );
}

export { VideoPanel };
