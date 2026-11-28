import { useMutation } from '@tanstack/react-query';
import { useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { ApiError } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import { deleteVideo, useVideo, videoKey } from '@/media/api';
import { describeUpload } from '@/media/labels';
import { pickVideo, recordVideo } from '@/media/pick';
import { uploadVideo, type UploadProgress } from '@/media/upload';
import { VideoPanel } from '@/media/video-panel';
import { refreshQuests, submitQuestVideo, type Quest } from '@/quests/api';
import { useQuestBoard } from '@/quests/claim';
import { questView } from '@/quests/labels';
import {
  beginVideoDraft,
  canContinueUpload,
  dropVideoDraft,
  markVideoUploaded,
  pickedOf,
  useVideoDraft,
  type VideoDraft,
} from '@/quests/video-drafts';
import { iconFor } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { QuestCard } from '@/ui/game/quest-card';
import { NoteList } from '@/ui/note-list';
import { ProgressBar } from '@/ui/progress-bar';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/** Where the phone's camera is asked to stop. The backend refuses anything over three minutes. */
const MAX_SECONDS = 180;

/**
 * One skill quest: what the video has to show, and the way to prove it. The player picks or
 * records a video, it goes up in parts and is checked, they look at it and hand it in. A reviewer
 * decides. Accepted, the quest is claimed here; turned down, the reviewer's words are shown and
 * another video can be handed in.
 */
export default function SkillQuestScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { quests, board, claim, celebrating } = useQuestBoard();

  if (!board) {
    return quests.isError ? (
      <ErrorState error={quests.error} onRetry={() => quests.refetch()} />
    ) : (
      <Loading label="Loading the quest" />
    );
  }
  const quest = board.skill.find((candidate) => candidate.id === id);
  if (!quest) {
    return (
      <Screen>
        <ScreenHeader title="Skill quest" backTo="/quests" />
        <Card size="flush">
          <EmptyState
            icon="video"
            title="Not open yet"
            line="Claim the quest that comes before this one first."
          />
        </Card>
      </Screen>
    );
  }

  const submission = quest.submission;
  const proven = quest.state !== 'OPEN';
  return (
    <Screen>
      <ScreenHeader title={quest.title} subtitle="Skill quest" backTo="/quests" />

      <ErrorNotice error={claim.error} />
      <QuestCard
        {...questView(quest)}
        glow={!celebrating}
        claiming={claim.isPending}
        onClaim={() => claim.mutate(quest)}
      />

      <Section label="What the video has to show">
        <Card>
          <NoteList
            notes={[
              ...(quest.detail ? [quest.detail] : []),
              'A reviewer watches the video and accepts it or turns it down.',
            ]}
          />
        </Card>
      </Section>

      {submission && (proven || submission.status === 'PENDING') ? (
        <Section label="Your video">
          <Card>
            <VideoPanel videoId={submission.videoId} />
            {!proven && <NoteList notes={['It is waiting for a reviewer.']} />}
          </Card>
        </Section>
      ) : (
        <ProveIt quest={quest} />
      )}
    </Screen>
  );
}

/**
 * Getting a video for the quest and handing it in. What was picked is remembered on the phone
 * (`quests/video-drafts.ts`), so an upload that was cut off goes on where it stopped, and a video
 * that is up waits here until the player hands it in or picks another.
 */
function ProveIt({ quest }: { quest: Quest }) {
  const draft = useVideoDraft(quest.id);
  const [progress, setProgress] = useState<UploadProgress | null>(null);
  const video = useVideo(draft?.uploaded ? draft.videoId : undefined);

  const upload = useMutation({
    mutationFn: async (toSend: VideoDraft) => {
      setProgress({ sentBytes: 0, totalBytes: toSend.video.sizeBytes });
      const uploaded = await uploadVideo(toSend.videoId, pickedOf(toSend), setProgress);
      queryClient.setQueryData(videoKey(toSend.videoId), uploaded);
      markVideoUploaded(toSend.questId);
    },
    onSettled: () => setProgress(null),
  });
  const choose = useMutation({
    mutationFn: async (from: 'camera' | 'library') =>
      from === 'camera' ? recordVideo(MAX_SECONDS) : pickVideo(),
    onSuccess: (picked) => {
      if (picked) {
        upload.mutate(beginVideoDraft(quest.id, picked));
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
      dropVideoDraft(unwanted.questId);
    },
  });
  const handIn = useMutation({
    mutationFn: (ready: VideoDraft) => submitQuestVideo(quest.id, ready.submissionId, ready.videoId),
    onSuccess: async () => {
      await refreshQuests();
      dropVideoDraft(quest.id);
    },
  });

  const busy = choose.isPending || upload.isPending || discard.isPending || handIn.isPending;
  const sending = progress ? describeUpload(progress.sentBytes, progress.totalBytes) : undefined;
  const stopped = draft && !draft.uploaded && !upload.isPending;
  const turnedDown = quest.submission?.status === 'REJECTED' ? quest.submission : undefined;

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
