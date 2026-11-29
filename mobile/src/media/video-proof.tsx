import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { View } from 'react-native';

import { ApiError } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import { iconFor } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { NoteList } from '@/ui/note-list';
import { ProgressBar } from '@/ui/progress-bar';
import { Section } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

import { deleteVideo, useVideo, videoKey } from './api';
import { describeUpload } from './labels';
import { pickVideo, recordVideo } from './pick';
import { uploadVideo, type UploadProgress } from './upload';
import {
  beginVideoDraft,
  canContinueUpload,
  dropVideoDraft,
  markVideoUploaded,
  pickedOf,
  useVideoDraft,
  type VideoDraft,
} from './video-drafts';
import { VideoPanel } from './video-panel';

/** Where the phone's camera is asked to stop. The backend refuses anything over three minutes. */
const MAX_SECONDS = 180;

type VideoProofProps = {
  /** What the video is to prove, as `video-drafts.ts` keys it. */
  draftKey: string;
  /** The reviewer turned the last video down. `note` is what they wrote, if anything. */
  turnedDown?: { note?: string };
  /**
   * Hands the video in under the draft's ids. Called when the player presses `Hand in`; the draft
   * is forgotten once it resolves, so it should also have asked for whatever shows the result.
   */
  onHandIn: (draft: VideoDraft) => Promise<unknown>;
};

/**
 * Getting a video as proof of something and handing it in: for a skill quest, or for a
 * leaderboard. The player picks or records a video, it goes up in parts and is checked, they look
 * at it and hand it in. What was picked is remembered on the phone (`video-drafts.ts`), so an
 * upload that was cut off goes on where it stopped, and a video that is up waits here until the
 * player hands it in or picks another.
 */
function VideoProof({ draftKey, turnedDown, onHandIn }: VideoProofProps) {
  const draft = useVideoDraft(draftKey);
  const [progress, setProgress] = useState<UploadProgress | null>(null);
  const video = useVideo(draft?.uploaded ? draft.videoId : undefined);

  const upload = useMutation({
    mutationFn: async (toSend: VideoDraft) => {
      setProgress({ sentBytes: 0, totalBytes: toSend.video.sizeBytes });
      const uploaded = await uploadVideo(toSend.videoId, pickedOf(toSend), setProgress);
      queryClient.setQueryData(videoKey(toSend.videoId), uploaded);
      markVideoUploaded(toSend.key);
    },
    onSettled: () => setProgress(null),
  });
  const choose = useMutation({
    mutationFn: async (from: 'camera' | 'library') =>
      from === 'camera' ? recordVideo(MAX_SECONDS) : pickVideo(),
    onSuccess: (picked) => {
      if (picked) {
        upload.mutate(beginVideoDraft(draftKey, picked));
      }
    },
  });
  const discard = useMutation({
    mutationFn: async (unwanted: VideoDraft) => {
      try {
        await deleteVideo(unwanted.videoId);
      } catch (error) {
        // Never started, or removed by the backend already: nothing is left to remove.
        if (!(error instanceof ApiError && error.code === 'video_not_found')) {
          throw error;
        }
      }
      queryClient.removeQueries({ queryKey: videoKey(unwanted.videoId) });
      dropVideoDraft(unwanted.key);
    },
  });
  const handIn = useMutation({
    mutationFn: (ready: VideoDraft) => onHandIn(ready),
    onSuccess: () => dropVideoDraft(draftKey),
  });

  const busy = choose.isPending || upload.isPending || discard.isPending || handIn.isPending;
  const sending = progress ? describeUpload(progress.sentBytes, progress.totalBytes) : undefined;
  const stopped = draft && !draft.uploaded && !upload.isPending;

  return (
    <>
      {turnedDown && (
        <Section label="Your last video">
          <Card>
            <NoteList
              notes={[
                'A reviewer turned it down. You can hand in another.',
                ...(turnedDown.note ? [`The reviewer wrote: ${turnedDown.note}`] : []),
              ]}
            />
          </Card>
        </Section>
      )}

      <Section label="Your video">
        <ErrorNotice error={choose.error ?? upload.error ?? discard.error ?? handIn.error} />

        {sending && (
          <Card>
            <ProgressBar value={sending.share} label="Upload" />
            <Text variant="muted" className="tabular-nums">
              Uploading: {sending.label}
            </Text>
          </Card>
        )}

        {draft?.uploaded && (
          <Card>
            <VideoPanel videoId={draft.videoId} />
            <View className="flex-row gap-3">
              <Button
                variant="secondary"
                className="flex-1"
                isDisabled={busy}
                onPress={() => discard.mutate(draft)}>
                <ButtonText>Use another</ButtonText>
              </Button>
              <SubmitButton
                className="flex-1"
                submitting={handIn.isPending}
                isDisabled={busy || video.data?.status !== 'READY'}
                onPress={() => handIn.mutate(draft)}>
                Hand in
              </SubmitButton>
            </View>
          </Card>
        )}

        {stopped && canContinueUpload(draft) && (
          <Card>
            <NoteList notes={['The upload of your video stopped before it was done.']} />
            <View className="flex-row gap-3">
              <Button
                variant="secondary"
                className="flex-1"
                isDisabled={busy}
                onPress={() => discard.mutate(draft)}>
                <ButtonText>Use another</ButtonText>
              </Button>
              <Button className="flex-1" isDisabled={busy} onPress={() => upload.mutate(draft)}>
                <ButtonText>Continue upload</ButtonText>
              </Button>
            </View>
          </Card>
        )}

        {(!draft || (stopped && !canContinueUpload(draft))) && !sending && (
          <Card>
            {draft && (
              <NoteList notes={['The upload of your video was cut off. Choose the video again.']} />
            )}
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
          </Card>
        )}
      </Section>
    </>
  );
}

export { VideoProof };
