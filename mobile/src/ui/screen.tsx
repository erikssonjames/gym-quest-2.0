import { router, type Href } from 'expo-router';
import { ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { cn } from '@/lib/utils';
import { Button } from '@/ui/button';
import { Text } from '@/ui/text';

/**
 * The frame every screen sits in: app background, safe-area padding, and scrolling so a form stays
 * reachable when the keyboard is up. Content is kept to a readable width on wide windows.
 */
function Screen({ className, children }: { className?: string; children: React.ReactNode }) {
  const insets = useSafeAreaInsets();
  return (
    <ScrollView
      className="flex-1 bg-background"
      contentContainerStyle={{ paddingTop: insets.top + 24, paddingBottom: insets.bottom + 24 }}
      keyboardShouldPersistTaps="handled"
      automaticallyAdjustKeyboardInsets>
      <View className={cn('w-full max-w-md gap-6 self-center px-5', className)}>{children}</View>
    </ScrollView>
  );
}

/**
 * Title block at the top of a screen. With `backTo`, a Back button returns to the previous screen,
 * or to that route when there is none (the screen was opened directly).
 */
function ScreenHeader({ title, subtitle, backTo }: { title: string; subtitle?: string; backTo?: Href }) {
  return (
    <View className="gap-2">
      {backTo && (
        <Button
          variant="ghost"
          size="sm"
          className="-ml-3 self-start"
          onPress={() => (router.canGoBack() ? router.back() : router.replace(backTo))}>
          <Text>‹ Back</Text>
        </Button>
      )}
      <Text variant="h3" role="heading" aria-level={1}>
        {title}
      </Text>
      {subtitle && <Text variant="muted">{subtitle}</Text>}
    </View>
  );
}

export { Screen, ScreenHeader };
