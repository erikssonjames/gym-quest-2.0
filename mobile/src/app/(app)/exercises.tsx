import { router, useLocalSearchParams } from 'expo-router';
import { Fragment, useState } from 'react';

import { joinMeta } from '@/lib/format';
import { useExercises, useLastSets } from '@/training/api';
import { equipmentLabel, kindOf, MUSCLE_GROUPS, muscleGroupLabel } from '@/training/labels';
import { addDraftExercise } from '@/training/plan-draft';
import { addExercise } from '@/training/store';
import type { Exercise } from '@/training/workout';
import { AppIcon, IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { SearchField } from '@/ui/search-field';
import { EmptyState, ErrorState } from '@/ui/states';

/**
 * The exercise catalog, to pick one from. `for` says where the pick goes: `session` adds it to the
 * workout being logged, `plan` to the planned workout being edited. Picking returns to that screen.
 */
export default function ExercisesScreen() {
  const { for: target } = useLocalSearchParams<{ for?: string }>();
  const catalog = useExercises();
  const lastSets = useLastSets();
  const [search, setSearch] = useState('');

  if (!catalog.data) {
    return catalog.isError ? (
      <ErrorState error={catalog.error} onRetry={() => catalog.refetch()} />
    ) : (
      <Loading label="Loading the exercises" />
    );
  }

  const pick = (exercise: Exercise) => {
    if (target === 'plan') {
      addDraftExercise(exercise);
    } else {
      // As many sets as the last time. The first time it is one, and the player adds to it.
      addExercise(exercise.id, lastSets(exercise.id).length);
    }
    router.back();
  };

  const wanted = search.trim().toLowerCase();
  const offered = catalog.data.filter(
    (exercise) => !exercise.retired && exercise.name.toLowerCase().includes(wanted)
  );
  // The known groups in their fixed order, then any this build has not heard of.
  const groups = [...new Set([...MUSCLE_GROUPS, ...offered.map((exercise) => exercise.muscleGroup)])]
    .map((group) => ({
      group,
      exercises: offered.filter((exercise) => exercise.muscleGroup === group),
    }))
    .filter(({ exercises }) => exercises.length > 0);

  return (
    <Screen>
      <ScreenHeader title="Exercises" backTo="/" />
      <SearchField label="Search exercises" value={search} onChangeText={setSearch} />

      {groups.length === 0 && (
        <Card size="flush">
          <EmptyState icon="search" title="No exercise found" line="Try another name." />
        </Card>
      )}

      {groups.map(({ group, exercises }) => (
        <Section key={group} label={muscleGroupLabel(group)}>
          <Card size="flush">
            {exercises.map((exercise, index) => (
              <Fragment key={exercise.id}>
                {index > 0 && <Divider />}
                <ListRow
                  onPress={() => pick(exercise)}
                  leading={<IconTile name={kindOf(exercise).icon} />}
                  title={exercise.name}
                  subtitle={joinMeta(equipmentLabel(exercise.equipment), kindOf(exercise).label)}
                  trailing={<AppIcon name="add" size="lg" className="text-muted-foreground" />}
                />
              </Fragment>
            ))}
          </Card>
        </Section>
      ))}
    </Screen>
  );
}
