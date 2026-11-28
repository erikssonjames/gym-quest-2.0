import { router, type Href } from 'expo-router';
import { ActivityIndicator, ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useCSSVariable } from 'uniwind';

import { iconFor } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Text } from '@/ui/text';

type ScreenProps = {
  children: React.ReactNode;
  /** Centre the content vertically when it is shorter than the screen. For the sign-in screens. */
  centered?: boolean;
};

/**
 * The frame every screen sits in: the screen background, safe-area padding, and scrolling so a form
 * stays reachable when the keyboard is up. One column, capped at 560px on wide displays, with the
 * design system's gap between sections.
 */
function Screen({ children, centered = false }: ScreenProps) {
  const insets = useSafeAreaInsets();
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

/** A group of related things under an uppercase label. */
function Section({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <View className="gap-2">
      <Text variant="label" className="px-1">
        {label}
      </Text>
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
