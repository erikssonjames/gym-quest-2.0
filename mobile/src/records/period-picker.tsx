import { useState } from 'react';
import { View } from 'react-native';

import { dayOf, type Span } from '@/lib/days';
import { Card } from '@/ui/card';
import { ChoiceChips } from '@/ui/choice-chips';
import { DateField } from '@/ui/date-field';
import { Segmented } from '@/ui/segmented';
import { Text } from '@/ui/text';

import { daysBefore, pick, PERIODS, withEnd, type Picked } from './period';

type PeriodPickerProps = { value: Picked; onChange: (value: Picked) => void };

/** Which days an analysis is about, and for days somebody picks also what they are next to. */
export function PeriodPicker({ value, onChange }: PeriodPickerProps) {
  const [today] = useState(() => dayOf(new Date()));
  const { choice, period, baseline } = value;
  return (
    <View className="gap-4">
      <ChoiceChips
        label="Period"
        options={PERIODS}
        chosen={[choice]}
        onPress={(next) => onChange(pick(next, value, today))}
      />
      {choice === 'CUSTOM' && (
        <Card>
          <Days span={period} today={today} onChange={(next) => onChange({ ...value, period: next })} />
          <View className="gap-2">
            <Text variant="label">Compare with</Text>
            <Segmented
              label="Compare with"
              options={[
                { value: 'BEFORE', label: 'The days before' },
                { value: 'OTHER', label: 'Other days' },
              ]}
              value={baseline ? 'OTHER' : 'BEFORE'}
              onChange={(next) =>
                onChange({ ...value, baseline: next === 'OTHER' ? daysBefore(period) : undefined })
              }
            />
          </View>
          {baseline && (
            <Days
              span={baseline}
              today={today}
              compared
              onChange={(next) => onChange({ ...value, baseline: next })}
            />
          )}
        </Card>
      )}
    </View>
  );
}

function Days(props: {
  span: Span;
  today: string;
  compared?: boolean;
  onChange: (span: Span) => void;
}) {
  const { span, today, compared = false, onChange } = props;
  return (
    <View className="gap-3">
      {(['from', 'to'] as const).map((end) => (
        <DateField
          key={end}
          label={`${end === 'from' ? 'First day' : 'Last day'}${compared ? ' to compare with' : ''}`}
          value={span[end]}
          latest={today}
          onChange={(day) => onChange(withEnd(span, end, day))}
        />
      ))}
    </View>
  );
}
