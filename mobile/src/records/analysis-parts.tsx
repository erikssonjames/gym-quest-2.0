import { Fragment } from 'react';
import { View } from 'react-native';

import { ApiError } from '@/api/errors';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Section } from '@/ui/screen';
import { Text } from '@/ui/text';

import { COUNTED, figureView } from './analysis';
import type { AnalysisFigure, ExerciseAnalysis } from './api';
import { firstDayNote, lengthNote } from './period';

/** What the screens about the records and the analysis have in common. */

/** Whether the backend refused with this code. */
export function hasCode(error: unknown, code: string): boolean {
  return error instanceof ApiError && error.code === code;
}

/** What to know about the two periods before reading anything into their numbers. Nothing when they are alike. */
export function PeriodNotes({
  firstDay,
  period,
  baseline,
}: Pick<ExerciseAnalysis, 'firstDay' | 'period' | 'baseline'>) {
  const first = firstDayNote(firstDay, period, baseline);
  // With nothing to compare with, how long those days are does not matter.
  const notes = firstDay > baseline.to ? [first] : [first, lengthNote(period, baseline)];
  const shown = notes.filter((note) => note !== undefined);
  return shown.length === 0 ? null : (
    <Card size="flush">
      {shown.map((note, index) => (
        <Fragment key={note}>
          {index > 0 && <Divider />}
          <ListRow leading={<IconTile name="note" />} title={note} titleLines={4} />
        </Fragment>
      ))}
    </Card>
  );
}

/** The numbers of a period, each with what it was in the other one. */
export function Figures({
  figures,
  kind,
}: {
  figures: AnalysisFigure[];
  kind?: ExerciseAnalysis['kind'];
}) {
  return (
    <Section label="In numbers">
      <Card size="flush">
        {figures.map((figure, index) => {
          const { title, before, amount, change } = figureView(figure, kind);
          return (
            <Fragment key={figure.metric}>
              {index > 0 && <Divider />}
              <View accessible className="min-h-16 flex-row items-center gap-3 px-4 py-3">
                <View className="min-w-0 flex-1 gap-0.5">
                  <Text variant="strong">{title}</Text>
                  <Text variant="muted" className="tabular-nums">
                    {before}
                  </Text>
                </View>
                <View className="items-end gap-0.5">
                  <Text variant="strong" className="tabular-nums">
                    {amount}
                  </Text>
                  {change && (
                    <Text variant="muted" className="tabular-nums">
                      {change}
                    </Text>
                  )}
                </View>
              </View>
            </Fragment>
          );
        })}
      </Card>
    </Section>
  );
}

const EXPLANATIONS = {
  counts: {
    title: 'What counts',
    line: 'The same sessions as for your records. A deleted one is gone from every number, and one that is held for a review is not in them yet. All weights are in kg.',
  },
  volume: {
    title: 'Volume',
    line: 'Weight × reps, added up over every set. On a bodyweight exercise only added weight counts.',
  },
  average: {
    title: 'Average working weight',
    line: `The weight of the average rep. A set below ${COUNTED.workingSetPercent}% of the session’s heaviest is taken for a warm-up and left out.`,
  },
  estimate: {
    title: 'Estimated one-rep max',
    line: `Weight × (1 + reps ÷ 30), from sets of ${COUNTED.estimateReps} reps or fewer. It is an estimate, not a lift you have done.`,
  },
  length: {
    title: 'Usual session length',
    line: 'The session in the middle when they are put in order by length, so one that was left running hardly changes it.',
  },
  trend: {
    title: 'Where it is going',
    line: `The straight line closest to the sessions of the period. It takes ${COUNTED.trendSessions} of them over ${COUNTED.trendDays} days, and it does not say what comes next.`,
  },
  plateau: {
    title: 'No new best',
    line: `Shown after ${COUNTED.plateauSessions} sessions over ${COUNTED.plateauDays} days without one. A break from training does not count.`,
  },
  muscles: {
    title: 'Direct and indirect sets',
    line: 'A set is direct for the muscles the exercise is done for, and indirect for the ones that work along. The two are never added up. Every set counts, warm-ups too.',
  },
  body: {
    title: 'What it does not say',
    line: 'Whether it was enough, whether a muscle has recovered, or whether you could get hurt.',
  },
} as const;

/** How the numbers on a screen are worked out, in words. */
export function HowItIsCounted({ explain }: { explain: (keyof typeof EXPLANATIONS)[] }) {
  return (
    <Section label="How it is counted">
      <Card>
        {explain.map((key) => (
          <View key={key} className="gap-0.5">
            <Text variant="strong">{EXPLANATIONS[key].title}</Text>
            <Text variant="muted">{EXPLANATIONS[key].line}</Text>
          </View>
        ))}
      </Card>
    </Section>
  );
}
