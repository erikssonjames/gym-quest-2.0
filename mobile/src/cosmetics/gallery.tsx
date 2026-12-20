import { useMutation } from '@tanstack/react-query';
import * as Sharing from 'expo-sharing';
import { router, useIsFocused } from 'expo-router';
import { useRef, useState } from 'react';
import { Modal, Platform, Pressable, View } from 'react-native';
import { captureRef, releaseCapture } from 'react-native-view-shot';

import { useUpdateProfile, type Me } from '@/auth/api';
import { useMembership } from '@/membership/api';
import { useProgression } from '@/progression/api';
import { PlayerAvatar } from '@/social/player-avatar';
import { AVATARS, avatarOf } from '@/ui/art/avatars';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { LevelCard, RankSurface } from '@/ui/game/level-card';
import { Screen, Section } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

import { portraitFor, portraits } from './catalog';
import { styleFor, styles } from './styles';

type Selection = { avatar: string } | { cardStyle: string };

export function Gallery({ user }: { user: Me }) {
  const { data: membership } = useMembership();
  const focused = useIsFocused();
  const [preview, setPreview] = useState<Selection>();
  const current = portraitFor(user.face?.avatar) ?? avatarOf(user.face?.avatar, user.id);
  const items = [
    { label: 'Standard', items: AVATARS },
    { label: 'Earned through training', items: portraits.filter((item) => item.level) },
    ...(membership?.shown
      ? [{ label: 'Plus portraits', items: portraits.filter((item) => !item.level) }]
      : []),
  ];

  return (
    <>
      {items.map(({ label, items }) => (
        <Section key={label} label={label}>
          <Card>
            <View className="flex-row flex-wrap justify-center gap-3">
              {items.map(({ id, name }) => {
                const equipped = !user.face?.pictureId && current.id === id;
                const level = portraitFor(id)?.level;
                return (
                  <Pressable
                    key={id}
                    accessibilityRole="button"
                    accessibilityState={{ selected: equipped }}
                    onPress={() => setPreview({ avatar: id })}
                    className="w-24 items-center gap-1 active:opacity-70">
                    <View
                      className={`rounded-full border-2 p-0.5 ${equipped ? 'border-primary' : 'border-transparent'}`}>
                      <PlayerAvatar player={{ id: user.id, face: { avatar: id } }} size={76} />
                    </View>
                    <Text variant="label">{name}</Text>
                    {level && <Text variant="muted">Level {level}</Text>}
                  </Pressable>
                );
              })}
            </View>
          </Card>
        </Section>
      ))}
      <Section label="Level cards">
        <View className="flex-row flex-wrap justify-between gap-y-3">
          {styles
            .filter((s) => !s.premium || membership?.shown)
            .map(({ id, name, premium, look }) => {
              const equipped = styleFor(user.face?.cardStyle).id === id;
              return (
                <Pressable
                  key={id}
                  accessibilityRole="button"
                  accessibilityState={{ selected: equipped }}
                  onPress={() => setPreview({ cardStyle: id })}
                  className="w-[48%] gap-1 active:opacity-70">
                  <View className="h-24 overflow-hidden rounded-lg bg-secondary">
                    {look && <RankSurface look={{ ...look, sheen: false }} />}
                    <View className="flex-1 justify-end p-3">
                      <Text variant="heading" style={look && { color: look.text }}>
                        {name}
                      </Text>
                    </View>
                  </View>
                  <Text variant="muted">{equipped ? 'Equipped' : premium ? 'Plus' : 'Standard'}</Text>
                </Pressable>
              );
            })}
        </View>
      </Section>
      {focused && preview && <Preview user={user} choice={preview} close={() => setPreview(undefined)} />}
    </>
  );
}

function Preview({ user, choice, close }: { user: Me; choice: Selection; close: () => void }) {
  const { data: progress } = useProgression();
  const { data: membership } = useMembership();
  const save = useUpdateProfile();
  const isAvatar = 'avatar' in choice;
  const portrait = isAvatar ? portraitFor(choice.avatar) : undefined;
  const card = styleFor(isAvatar ? user.face?.cardStyle : choice.cardStyle);
  const face = isAvatar ? { avatar: choice.avatar } : user.face;
  const name = isAvatar ? (portrait ?? avatarOf(choice.avatar, user.id)).name : card.name;
  const required = portrait?.level;
  const premium = isAvatar ? Boolean(portrait && !required) : card.premium;
  const locked = premium && (!membership?.active || (!isAvatar && membership.tier === 'LITE'));
  const earned = !required || (progress?.level ?? 0) >= required;
  const equipped = isAvatar
    ? !user.face?.pictureId && user.face?.avatar === choice.avatar
    : styleFor(user.face?.cardStyle).id === card.id;
  const snapshot = useRef<React.ComponentRef<typeof View>>(null);
  const size = useRef({ width: 0, height: 0 });
  const share = useMutation({
    mutationFn: async () => {
      const { width, height } = size.current;
      if (!snapshot.current || !width || !height) return;
      const web = Platform.OS === 'web';
      // Allow the static portrait to render before taking the snapshot.
      await new Promise<void>((resolve) =>
        requestAnimationFrame(() => requestAnimationFrame(() => resolve()))
      );
      if (!snapshot.current) return;
      const uri = await captureRef(snapshot.current, {
        format: 'png',
        width: 1200,
        height: Math.round((1200 * height) / width),
        result: web ? 'data-uri' : 'tmpfile',
      });
      if (web) {
        const link = document.createElement('a');
        link.download = 'HeroWeight.png';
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
  const busy = save.isPending || share.isPending;

  return (
    <Modal animationType="fade" onRequestClose={close}>
      <Screen>
        <View className="flex-row items-center justify-between">
          <Text variant="title">{name}</Text>
          <Button variant="secondary" onPress={close}>
            <ButtonText>Close</ButtonText>
          </Button>
        </View>
        <Text variant="label">
          {required ? `Earned at level ${required}` : premium ? 'HeroWeight Plus' : 'Standard'}
        </Text>
        <View
          ref={snapshot}
          collapsable={false}
          className="gap-4 bg-background p-3"
          onLayout={(event) => {
            size.current = event.nativeEvent.layout;
          }}>
          <View className="items-center gap-2">
            <PlayerAvatar
              animated={!share.isPending}
              player={{ id: user.id, face }}
              size={isAvatar ? 192 : 84}
            />
            <Text variant="heading" numberOfLines={1}>
              @{user.username}
            </Text>
          </View>
          {progress && <LevelCard {...progress} still={share.isPending} cardStyle={card.id} />}
          <Text variant="label" className="text-center">
            HeroWeight
          </Text>
        </View>
        <ErrorNotice error={save.error ?? share.error} />
        {locked ? (
          <Button
            onPress={() => {
              router.push({
                pathname: '/plus',
                params: isAvatar ? { avatar: choice.avatar } : { card: card.id },
              });
            }}>
            <ButtonText>Explore HeroWeight Plus</ButtonText>
          </Button>
        ) : !earned ? (
          <Text>Reach level {required} to wear this portrait.</Text>
        ) : (
          <>
            {isAvatar && user.face?.pictureId && (
              <Text>Equipping this avatar removes your uploaded photo.</Text>
            )}
            <SubmitButton
              submitting={save.isPending}
              isDisabled={busy || equipped}
              onPress={() => save.mutate(choice, { onSuccess: close })}>
              {equipped ? 'Equipped' : isAvatar ? 'Equip avatar' : 'Equip level card'}
            </SubmitButton>
            {progress && equipped && (
              <SubmitButton submitting={share.isPending} isDisabled={busy} onPress={() => share.mutate()}>
                {Platform.OS === 'web' ? 'Download card' : 'Share card'}
              </SubmitButton>
            )}
          </>
        )}
      </Screen>
    </Modal>
  );
}
