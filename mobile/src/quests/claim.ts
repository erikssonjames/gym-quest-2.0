import { useMutation } from '@tanstack/react-query';
import { useEffect, useState } from 'react';

import { queryClient } from '@/api/query-client';
import { refreshProgressionSoon } from '@/progression/api';
import { EARNED_MOMENT_MS } from '@/ui/game/reward';

import { claimQuest, useQuests, type Quest, type QuestBoard } from './api';
import { QUESTS } from './keys';
import { withQuest } from './labels';

/** A little longer than the earned moment, so the card has settled before anything moves. */
const HOLD_MS = EARNED_MOMENT_MS + 300;

/**
 * The player's quests, with claiming. `board` is what a screen shows.
 *
 * When a quest is claimed, its card celebrates where it stands. But the backend's next answer can
 * move things at once: a claimed journey quest makes way for the next step, and a quest of a day
 * that is over leaves the list. So for the length of the earned moment the board is held as it was,
 * with only the claimed quest changed, and the backend's answer is shown after that.
 */
export function useQuestBoard() {
  const quests = useQuests();
  const [held, setHeld] = useState<QuestBoard | null>(null);

  useEffect(() => {
    if (!held) {
      return;
    }
    const timer = setTimeout(() => setHeld(null), HOLD_MS);
    return () => clearTimeout(timer);
  }, [held]);

  const claim = useMutation({
    mutationFn: (quest: Quest) => claimQuest(quest),
    onSuccess: (claimed) => {
      const board = queryClient.getQueryData<QuestBoard>([...QUESTS, 'board']);
      if (board) {
        const changed = withQuest(board, claimed);
        queryClient.setQueryData([...QUESTS, 'board'], changed);
        setHeld(changed);
      }
      // The XP is paid a moment after the claim; the levels and the quests follow it.
      refreshProgressionSoon();
    },
  });

  return {
    quests,
    board: held ?? quests.data,
    claim,
    /** A claim is being celebrated: nothing else on the screen should glow. */
    celebrating: held !== null,
  };
}
