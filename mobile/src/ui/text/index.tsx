import type { VariantProps } from '@gluestack-ui/utils/nativewind-utils';
import React from 'react';
import { Text as RNText } from 'react-native';

import { textStyle } from './styles';

type TextProps = React.ComponentProps<typeof RNText> & VariantProps<typeof textStyle>;

/** All text in the app. `variant` picks a step of the type scale; `className` is for colour and layout. */
const Text = React.forwardRef<React.ComponentRef<typeof RNText>, TextProps>(function Text(
  { className, variant = 'body', ...props },
  ref
) {
  return <RNText className={textStyle({ variant, class: className })} {...props} ref={ref} />;
});

Text.displayName = 'Text';

export { Text };
