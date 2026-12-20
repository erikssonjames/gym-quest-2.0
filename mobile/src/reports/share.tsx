import { useMutation } from '@tanstack/react-query';
import * as Sharing from 'expo-sharing';
import { useRef, useState } from 'react';
import { Modal, Platform, View } from 'react-native';
import { captureRef, releaseCapture } from 'react-native-view-shot';

import { BrandMark } from '@/ui/brand-mark';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { CheckRow } from '@/ui/check-row';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, Section } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

import type { WeeklyReport } from './api';
import { shareables, sharedAtFirst, weekName } from './words';

type ShareReportProps = { report: WeeklyReport; close: () => void };

/**
 * A picture of a week to share, with the statistics the player ticks and nothing else: no name and
 * no picture of the player. Nothing is sent to the backend; the phone shares the picture itself.
 */
export function ShareReport({ report, close }: ShareReportProps) {
  const all = shareables(report);
  const [chosen, setChosen] = useState(() => sharedAtFirst(report));
  const shown = all.filter((one) => chosen.has(one.key));
  const snapshot = useRef<React.ComponentRef<typeof View>>(null);
  const size = useRef({ width: 0, height: 0 });

  const share = useMutation({
    mutationFn: async () => {
      const { width, height } = size.current;
      if (!snapshot.current || !width || !height) return;
      const web = Platform.OS === 'web';
      const uri = await captureRef(snapshot.current, {
        format: 'png',
        width: 1080,
        height: Math.round((1080 * height) / width),
        result: web ? 'data-uri' : 'tmpfile',
      });
      if (web) {
        const link = document.createElement('a');
        link.download = 'HeroWeight week.png';
        link.href = uri;
        link.click();
      } else {
        try {
          await Sharing.shareAsync(uri, { mimeType: 'image/png', UTI: 'public.png' });
        } finally {
          releaseCapture(uri);
        }
      }
    },
  });

  const toggle = (key: string, on: boolean) =>
    setChosen((before) => {
      const next = new Set(before);
      if (on) next.add(key);
      else next.delete(key);
      return next;
    });

  return (
    <Modal animationType="fade" onRequestClose={close}>
      <Screen>
        <View className="flex-row items-center justify-between">
          <Text variant="title">Share</Text>
          <Button variant="secondary" onPress={close}>
            <ButtonText>Close</ButtonText>
          </Button>
        </View>

        <View
          ref={snapshot}
          collapsable={false}
          className="gap-4 rounded-lg bg-background p-3"
          onLayout={(event) => {
            size.current = event.nativeEvent.layout;
          }}>
          <Card>
            <View className="gap-4">
              <View className="flex-row items-center gap-3">
                <BrandMark size={40} />
                <View className="flex-1">
                  <Text variant="label">My week</Text>
                  <Text variant="heading">{weekName(report)}</Text>
                </View>
              </View>
              {shown.length === 0 ? (
                <Text variant="muted">Tick what to show below.</Text>
              ) : (
                // The numbers two to a row, and what is a sentence across the whole width.
                <View className="flex-row flex-wrap gap-y-4">
                  {shown.map((one) => (
                    <View key={one.key} className={`gap-0.5 ${one.short ? 'w-1/2 pr-2' : 'w-full'}`}>
                      <Text variant="label">{one.label}</Text>
                      <Text variant={one.short ? 'stat' : 'strong'}>{one.value}</Text>
                    </View>
                  ))}
                </View>
              )}
            </View>
          </Card>
          <Text variant="label" className="text-center">
            HeroWeight
          </Text>
        </View>

        <Section label="On the picture">
          <Card>
            <View className="gap-4">
              {all.map((one) => (
                <CheckRow
                  key={one.key}
                  checked={chosen.has(one.key)}
                  onChange={(on) => toggle(one.key, on)}
                  label={one.label}>
                  <Text variant="strong">{one.label}</Text>
                  <Text variant="muted">{one.value}</Text>
                </CheckRow>
              ))}
            </View>
          </Card>
        </Section>

        <ErrorNotice error={share.error} />
        <SubmitButton
          submitting={share.isPending}
          disabled={shown.length === 0}
          onPress={() => share.mutate()}>
          {Platform.OS === 'web' ? 'Download the picture' : 'Share the picture'}
        </SubmitButton>
      </Screen>
    </Modal>
  );
}
