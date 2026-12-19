import { Pressable, View } from 'react-native';

import { AppIcon } from '@/ui/app-icon';
import { Input, InputField } from '@/ui/input';
import { Text } from '@/ui/text';

/** One number of a set, as text: the weight, the reps, or the seconds. */
export type SetEntryField = {
  /** What a screen reader calls the field: `Set 2, reps`. */
  label: string;
  value: string;
  onChange: (value: string) => void;
  /** The number can have a fraction, so the keyboard needs a point. */
  fraction?: boolean;
  /** What is wrong with the value. Said under the row. */
  error?: string;
};

type SetEntryRowProps = {
  /** Which set of its exercise this is, counting from 1. */
  number: number;
  /** `next` is the one set to do now; it stands out from the ones after it. */
  state: 'done' | 'next' | 'later';
  fields: [SetEntryField, SetEntryField];
  /** The player is done typing in one of the fields. */
  onBlur: () => void;
  onTick: () => void;
  /** What a screen reader calls the tick: `Log set 2 of Bench Press`. */
  tickLabel: string;
};

const DISC = { done: 'bg-transparent', next: 'bg-foreground', later: 'bg-secondary' };
const DISC_TEXT = { done: 'text-foreground', next: 'text-background', later: 'text-muted-foreground' };
const EDGE = { done: 'border-transparent bg-transparent', next: 'border-input', later: 'border-border' };
const VALUE = {
  done: 'font-bold text-foreground',
  next: 'font-bold text-foreground',
  later: 'text-muted-foreground',
};
const TICK = {
  done: 'border-primary bg-primary',
  next: 'border-primary bg-primary-soft',
  later: 'border-transparent bg-secondary',
};
const TICK_ICON = { done: 'text-primary-foreground', next: 'text-primary', later: 'text-muted-foreground' };

/**
 * A set while logging: its number, two fields, and the tick that says it is done. It is lower than
 * a form field, so that an exercise of five sets leaves room for the next one; the tick can be hit
 * over the whole height of the row. `SetEntryHead` names the columns.
 */
function SetEntryRow({ number, state, fields, onBlur, onTick, tickLabel }: SetEntryRowProps) {
  const errors = fields.flatMap((field) => (field.error ? [field.error] : []));
  return (
    <View>
      <View
        className={`flex-row items-center gap-2 rounded-sm px-1.5 py-px ${state === 'done' ? 'bg-primary-soft' : ''}`}>
        <View className={`h-6 w-6 items-center justify-center rounded-full ${DISC[state]}`}>
          <Text variant="muted" className={`font-bold tabular-nums ${DISC_TEXT[state]}`}>
            {number}
          </Text>
        </View>
        {fields.map((field) => (
          <View key={field.label} className="min-w-0 flex-1">
            <Input isInvalid={Boolean(field.error)} className={`h-9 rounded-sm px-1 ${EDGE[state]}`}>
              <InputField
                aria-label={field.label}
                value={field.value}
                placeholder="–"
                onChangeText={field.onChange}
                onBlur={onBlur}
                inputMode={field.fraction ? 'decimal' : 'numeric'}
                selectTextOnFocus
                className={`py-0 text-center text-[16px] tabular-nums ${VALUE[state]}`}
              />
            </Input>
          </View>
        ))}
        <Pressable
          accessibilityRole="button"
          aria-label={tickLabel}
          aria-pressed={state === 'done'}
          hitSlop={{ top: 2, bottom: 2, left: 4, right: 12 }}
          onPress={onTick}
          className={`h-9 w-11 items-center justify-center rounded-sm border-2 active:opacity-80 ${TICK[state]}`}>
          <AppIcon name="check" className={`h-5 w-5 ${TICK_ICON[state]}`} />
        </Pressable>
      </View>
      {errors.map((error) => (
        <Text key={error} variant="muted" role="alert" className="pb-1 pl-9 text-destructive">
          {error}
        </Text>
      ))}
    </View>
  );
}

/** The names of the two columns of fields, over the rows. */
function SetEntryHead({ columns }: { columns: [string, string] }) {
  return (
    <View aria-hidden className="flex-row gap-2 px-1.5">
      <View className="w-6" />
      {columns.map((column) => (
        <Text key={column} variant="label" className="flex-1 text-center">
          {column}
        </Text>
      ))}
      <View className="w-11" />
    </View>
  );
}

export { SetEntryHead, SetEntryRow };
