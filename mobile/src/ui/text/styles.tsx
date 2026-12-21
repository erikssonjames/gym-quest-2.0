import { tva } from '@gluestack-ui/utils/nativewind-utils';

/**
 * The HeroWeight type scale. These variants are the only text styles: a screen picks one, it does not
 * set a size or weight of its own. The app uses the system font, so there is no font family here.
 */
export const textStyle = tva({
  base: 'text-foreground',
  variants: {
    variant: {
      /** One per screen: its name. */
      title: 'text-[32px] leading-[38px] font-extrabold tracking-[-0.6px]',
      /** The name of a tab, in its `TopBar`: as small as it can be and still say where you are. */
      barTitle: 'text-[22px] leading-7 font-extrabold tracking-[-0.4px]',
      /** The one headline of a hero card or a dialog. */
      heading: 'text-[18px] leading-6 font-bold tracking-[-0.2px]',
      /** The title of a row or a card. */
      strong: 'text-[15px] leading-5 font-semibold',
      /** Running text, and what is typed into a field. */
      body: 'text-[15px] leading-[22px]',
      /** Metadata under a title: dates, counts, units. */
      muted: 'text-[13px] leading-[18px] text-muted-foreground',
      /** Section headers, field labels, the caption under a stat. Always uppercase. */
      label: 'text-[12px] leading-4 font-bold uppercase tracking-[0.8px] text-muted-foreground',
      /** An XP amount at the moment it is earned. */
      reward: 'text-[24px] leading-[30px] font-extrabold tracking-[-0.3px] text-xp tabular-nums',
      /** A big number above a label. */
      stat: 'text-[22px] leading-7 font-extrabold tracking-[-0.3px] tabular-nums',
    },
  },
});
