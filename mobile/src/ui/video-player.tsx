import { useVideoPlayer, VideoView } from 'expo-video';
import { View } from 'react-native';

type VideoPlayerProps = {
  /** Where the video plays from. A signed address that works for a while. */
  uri: string;
  /** The size of the picture, to keep its shape. Without them the player is 16 by 9. */
  width?: number;
  height?: number;
  /** What the video shows, for a screen reader: `Video of the lift`. */
  label: string;
};

/** The shapes the player takes at most: an upright phone video is not let grow past 4 by 5. */
const WIDEST = 16 / 9;
const TALLEST = 4 / 5;

/**
 * Plays one video with the phone's own controls. It does not start by itself. The picture keeps
 * its shape inside the frame, and the frame can go full screen.
 */
function VideoPlayer({ uri, width, height, label }: VideoPlayerProps) {
  const player = useVideoPlayer(uri, (created) => {
    created.loop = false;
  });
  const shape = width && height ? Math.min(WIDEST, Math.max(TALLEST, width / height)) : WIDEST;
  return (
    <View
      accessible
      accessibilityLabel={label}
      className="w-full overflow-hidden rounded-md bg-secondary"
      style={{ aspectRatio: shape }}>
      <VideoView
        player={player}
        nativeControls
        contentFit="contain"
        fullscreenOptions={{ enable: true }}
        style={{ width: '100%', height: '100%' }}
      />
    </View>
  );
}

export { VideoPlayer };
