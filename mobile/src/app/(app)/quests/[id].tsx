import { useLocalSearchParams } from 'expo-router';

import { questVideoKey } from '@/media/video-drafts';
import { VideoPanel } from '@/media/video-panel';
import { VideoProof } from '@/media/video-proof';
import { refreshQuests, submitQuestVideo } from '@/quests/api';
import { useQuestBoard } from '@/quests/claim';
import { questView } from '@/quests/labels';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { QuestCard } from '@/ui/game/quest-card';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';

/**
 * One skill quest: what the video has to show, and the way to prove it (`media/video-proof.tsx`).
 * A reviewer decides. Accepted, the quest is claimed here; turned down, the reviewer's words are
 * shown and another video can be handed in.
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
        <VideoProof
          draftKey={questVideoKey(quest.id)}
          turnedDown={submission?.status === 'REJECTED' ? { note: submission.note } : undefined}
          onHandIn={async (draft) => {
            await submitQuestVideo(quest.id, draft.submissionId, draft.videoId);
            await refreshQuests();
          }}
        />
      )}
    </Screen>
  );
}
