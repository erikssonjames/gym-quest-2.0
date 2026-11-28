import { useCSSVariable } from 'uniwind';

import { iconFor } from '@/ui/app-icon';
import { Input, InputField, InputIcon } from '@/ui/input';

type SearchFieldProps = {
  value: string;
  onChangeText: (value: string) => void;
  /** What is being searched, for a screen reader and as the placeholder: `Search exercises`. */
  label: string;
};

/** The box above a long list that narrows it down as you type. Not part of a form. */
function SearchField({ value, onChangeText, label }: SearchFieldProps) {
  const placeholderColor = useCSSVariable('--color-muted-foreground');
  return (
    <Input>
      <InputIcon as={iconFor('search')} />
      <InputField
        aria-label={label}
        placeholder={label}
        placeholderTextColor={typeof placeholderColor === 'string' ? placeholderColor : undefined}
        value={value}
        onChangeText={onChangeText}
        autoCapitalize="none"
        autoCorrect={false}
        returnKeyType="search"
      />
    </Input>
  );
}

export { SearchField };
