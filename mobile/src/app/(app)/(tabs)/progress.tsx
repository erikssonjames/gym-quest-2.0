import { Card } from '@/ui/card';
import { Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState } from '@/ui/states';

/** Progress: the level, the quests and the badges. */
export default function ProgressScreen() {
  return (
    <Screen>
      <ScreenHeader title="Progress" />
      <Card size="flush">
        <EmptyState
          icon="progress"
          title="Nothing earned yet"
          line="XP, quests and badges show up here."
        />
      </Card>
    </Screen>
  );
}
