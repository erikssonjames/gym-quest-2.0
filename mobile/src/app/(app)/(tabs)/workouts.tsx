import { Card } from '@/ui/card';
import { Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState } from '@/ui/states';

/** Workouts: the plans the player has saved. */
export default function WorkoutsScreen() {
  return (
    <Screen>
      <ScreenHeader title="Workouts" />
      <Card size="flush">
        <EmptyState
          icon="workouts"
          title="No workouts yet"
          line="Workouts you plan show up here."
        />
      </Card>
    </Screen>
  );
}
