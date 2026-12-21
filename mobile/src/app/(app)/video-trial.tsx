import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { View } from 'react-native';

import { queryClient } from '@/api/query-client';
import { newId } from '@/lib/ids';
import { deleteVideo, videoKey } from '@/media/api';
import { describeUpload } from '@/media/labels';
import { pickVideo, recordVideo } from '@/media/pick';
import { uploadVideo, type PickedVideo, type UploadProgress } from '@/media/upload';
import { VideoPanel } from '@/media/video-panel';
import { iconFor } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { NoteList } from '@/ui/note-list';
import { ProgressBar } from '@/ui/progress-bar';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { Text } from '@/ui/text';

/** Where the phone's camera is asked to stop. The backend refuses anything over three minutes. */
const MAX_SECONDS = 180;

/**
 * Development builds only: sends a video through the real pipeline, to try it on a phone or in a
 * browser before a feature uses it. Pick or record one, watch it go up in parts, be checked, and
 * play back. Nothing is made of the video, so the backend removes it after a day; `Remove` does it
 * at once. Players get to upload a video where one is asked for, which is global records and
 * verified badges, not here.
 */
export default function VideoTrialScreen() {
  const [videoId, setVideoId] = useState<string | null>(null);
  const [progress, setProgress] = useState<UploadProgress | null>(null);

  const upload = useMutation({
    mutationFn: async (video: PickedVideo) => {
      const id = newId();
      setVideoId(null);
      setProgress({ sentBytes: 0, totalBytes: video.sizeBytes });
      const uploaded = await uploadVideo(id, video, setProgress);
      queryClient.setQueryData(videoKey(id), uploaded);
      setVideoId(id);
    },
    onSettled: () => setProgress(null),
  });
  const choose = useMutation({
    mutationFn: async (from: 'camera' | 'library') =>
      from === 'camera' ? recordVideo(MAX_SECONDS) : pickVideo(),
    onSuccess: (video) => {
      if (video) {
        upload.mutate(video);
      }
    },
  });
  const remove = useMutation({
    mutationFn: async (id: string) => deleteVideo(id),
    onSuccess: (_, id) => {
      queryClient.removeQueries({ queryKey: videoKey(id) });
      setVideoId(null);
    },
  });

  const busy = choose.isPending || upload.isPending || remove.isPending;
  const sending = progress ? describeUpload(progress.sentBytes, progress.totalBytes) : undefined;

  return (
    <Screen>
      <ScreenHeader
        title="Video upload trial"
        subtitle="Sends a video through the real pipeline. Development builds only."
        backTo="/settings"
      />

      <Card>
        <NoteList
          notes={[
            'The video goes to the object store in parts, is checked by the backend, and plays back from the store.',
            'Nothing is made of it. The backend removes it after a day.',
          ]}
        />
        <View className="flex-row gap-3">
          <Button
            variant="secondary"
            className="flex-1"
            isDisabled={busy}
            onPress={() => choose.mutate('library')}>
            <ButtonIcon as={iconFor('pickVideo')} />
            <ButtonText>Pick a video</ButtonText>
          </Button>
          <Button className="flex-1" isDisabled={busy} onPress={() => choose.mutate('camera')}>
            <ButtonIcon as={iconFor('record')} />
            <ButtonText>Record</ButtonText>
          </Button>
        </View>
        <ErrorNotice error={choose.error ?? upload.error ?? remove.error} />
      </Card>

      {sending && (
        <Section label="Uploading">
          <Card>
            <ProgressBar value={sending.share} label="Upload" />
            <Text variant="muted" className="tabular-nums">
              {sending.label}
            </Text>
          </Card>
        </Section>
      )}

      {videoId && (
        <Section label="The video">
          <Card>
            <VideoPanel videoId={videoId} />
            <Button variant="secondary" isDisabled={busy} onPress={() => remove.mutate(videoId)}>
              <ButtonIcon as={iconFor('delete')} />
              <ButtonText>Remove</ButtonText>
            </Button>
          </Card>
        </Section>
      )}
    </Screen>
  );
}
