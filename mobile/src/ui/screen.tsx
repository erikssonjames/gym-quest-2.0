import { router, type Href } from 'expo-router';
import { ActivityIndicator, ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useCSSVariable } from 'uniwind';

import { AppIcon, iconFor, type IconName } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Text } from '@/ui/text';

type ScreenProps = {
  children: React.ReactNode;
  /** Centre the content vertically when it is shorter than the screen. For the sign-in screens. */
  centered?: boolean;
  /**
   * Stays at the top while the rest scrolls, in the place of a `ScreenHeader`. The things under it
   * stand close together: it is for a screen that is worked on, not read.
   */
  bar?: React.ReactNode;
  /** Stays at the bottom, under what scrolls: something to know that must not move the rest. */
  footer?: React.ReactNode;
};

/**
 * The frame every screen sits in: the screen background, safe-area padding, and scrolling so a form
 * stays reachable when the keyboard is up. One column, capped at 560px on wide displays, with the
 * design system's gap between sections.
 */
function Screen({ children, centered = false, bar, footer }: ScreenProps) {
  const insets = useSafeAreaInsets();
  if (bar) {
    return (
      <View className="flex-1 bg-background">
        <View className="bg-card" style={{ paddingTop: insets.top }}>
          {bar}
        </View>
        <ScrollView
          className="flex-1"
          contentContainerStyle={{ paddingTop: 10, paddingBottom: insets.bottom + 32 }}
          keyboardShouldPersistTaps="handled"
          automaticallyAdjustKeyboardInsets>
          <View className="w-full max-w-[560px] gap-2 self-center px-3">{children}</View>
        </ScrollView>
        {footer && (
          <View
            className="w-full max-w-[560px] self-center px-3 pt-2"
            style={{ paddingBottom: insets.bottom + 8 }}>
            {footer}
          </View>
        )}
      </View>
    );
  }
  return (
    <ScrollView
      className="flex-1 bg-background"
      contentContainerStyle={{
        flexGrow: 1,
        justifyContent: centered ? 'center' : 'flex-start',
        paddingTop: insets.top + 16,
        paddingBottom: insets.bottom + 32,
      }}
      keyboardShouldPersistTaps="handled"
      automaticallyAdjustKeyboardInsets>
      <View className="w-full max-w-[560px] gap-6 self-center px-4">{children}</View>
    </ScrollView>
  );
}

type ScreenHeaderProps = {
  title: string;
  subtitle?: string;
  /** Shows a Back button. It returns to the previous screen, or to this route when there is none. */
  backTo?: Href;
  /** One thing at the right end, level with the foot of the title: the streak chip on Train. */
  accessory?: React.ReactNode;
};

/** The top of a screen: its one title, and optionally a way back and a line under the title. */
function ScreenHeader({ title, subtitle, backTo, accessory }: ScreenHeaderProps) {
  return (
    <View className="gap-2">
      {backTo && (
        <Button
          variant="link"
          size="inline"
          className="self-start"
          onPress={() => (router.canGoBack() ? router.back() : router.replace(backTo))}>
          <ButtonIcon as={iconFor('back')} />
          <ButtonText>Back</ButtonText>
        </Button>
      )}
      <View className="flex-row items-end gap-3">
        <View className="min-w-0 flex-1 gap-2">
          <Text variant="title" role="heading" aria-level={1}>
            {title}
          </Text>
          {subtitle && <Text className="text-muted-foreground">{subtitle}</Text>}
        </View>
        {accessory}
      </View>
    </View>
  );
}

const SECTION_ICON = {
  neutral: 'text-muted-foreground',
  primary: 'text-primary',
  xp: 'text-xp',
  streak: 'text-streak',
  record: 'text-record',
};

type SectionProps = {
  label: string;
  /**
   * What the section is about, in front of its label. For a screen that lists unlike things under
   * each other: the icon and its colour tell them apart before a word is read.
   */
  icon?: IconName;
  tone?: keyof typeof SECTION_ICON;
  /** A few words at the right end: `1 of 3 done`. */
  note?: string;
  children: React.ReactNode;
};

/** A group of related things under an uppercase label. */
function Section({ label, icon, tone = 'neutral', note, children }: SectionProps) {
  return (
    <View className="gap-2">
      <View className="flex-row items-center gap-1.5 px-1">
        {icon && <AppIcon name={icon} size="sm" className={SECTION_ICON[tone]} />}
        <Text variant="label" className={icon ? 'flex-1 text-foreground' : 'flex-1'}>
          {label}
        </Text>
        {note && <Text variant="muted">{note}</Text>}
      </View>
      {children}
    </View>
  );
}

/** Shown alone while a screen's data loads. */
function Loading({ label }: { label: string }) {
  const color = useCSSVariable('--color-primary');
  return (
    <View className="flex-1 items-center justify-center bg-background">
      <ActivityIndicator
        accessibilityLabel={label}
        color={typeof color === 'string' ? color : undefined}
      />
    </View>
  );
}

export { Loading, Screen, ScreenHeader, Section };
