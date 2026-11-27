import { tva , isWeb } from '@gluestack-ui/utils/nativewind-utils';
const baseStyle = isWeb ? 'flex flex-col relative z-0' : '';

export const cardStyle = tva({
  base: `${baseStyle} flex-col bg-card border border-border rounded-lg`,
  variants: {
    size: {
      default: 'p-4 gap-3',
      sm: 'p-3 gap-2',
      // For a list: rows bring their own padding and are split by dividers.
      flush: 'overflow-hidden',
    },
  },
  defaultVariants: {
    size: 'default',
  },
});
