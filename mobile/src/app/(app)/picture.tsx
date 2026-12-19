import { useMutation } from '@tanstack/react-query';
import { Pressable, View } from 'react-native';

import { useMe, useRemovePicture, useSetPicture, useUpdateProfile } from '@/auth/api';
import { pickPicture } from '@/media/pick';
import { PlayerAvatar } from '@/social/player-avatar';
import { iconFor } from '@/ui/app-icon';
import { avatarOf, AVATARS } from '@/ui/art/avatars';
import { Avatar } from '@/ui/avatar';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * How the player is shown to others: a photo of their own, or one of the drawn avatars. Somebody
 * who does nothing here has an avatar already, picked by their id. Choosing an avatar takes the
 * photo down, and taking the photo down brings the avatar back.
 */
export default function PictureScreen() {
  const me = useMe();
  const choose = useUpdateProfile();
  const send = useSetPicture();
  const remove = useRemovePicture();
  const pick = useMutation({
    mutationFn: async () => {
      const picked = await pickPicture();
      if (picked) {
        await send.mutateAsync(picked);
      }
    },
  });
  const user = me.data;
  if (!user) {
    return null; // the layout above only renders this screen once the account has loaded
  }
  const hasPicture = Boolean(user.face?.pictureId);
  const current = avatarOf(user.face?.avatar, user.id);
  const busy = choose.isPending || pick.isPending || remove.isPending;

  return (
    <Screen>
      <ScreenHeader
        title="Picture and avatar"
        subtitle="Everybody who uses HeroWeight can see it next to your name."
        backTo="/profile"
      />

      <View className="items-center">
        <PlayerAvatar player={user} size={128} />
      </View>

      <ErrorNotice error={pick.error ?? remove.error ?? choose.error} />

      <Section label="Your own picture">
        <SubmitButton submitting={pick.isPending} isDisabled={busy} onPress={() => pick.mutate()}>
          {hasPicture ? 'Choose another photo' : 'Choose a photo'}
        </SubmitButton>
        {hasPicture && (
          <Button variant="secondary" isDisabled={busy} onPress={() => remove.mutate()}>
            <ButtonIcon as={iconFor('delete')} />
            <ButtonText>Take the photo down</ButtonText>
          </Button>
        )}
        <Text variant="muted" className="px-1">
          A square from the middle is kept, and nothing else from the file, such as where it was taken.
        </Text>
      </Section>

      <Section label="Or an avatar">
        <Card>
          <View accessibilityRole="radiogroup" className="flex-row flex-wrap justify-center gap-3">
            {AVATARS.map((avatar) => {
              const chosen = !hasPicture && avatar.id === current.id;
              return (
                <Pressable
                  key={avatar.id}
                  accessibilityRole="radio"
                  accessibilityLabel={avatar.name}
                  accessibilityState={{ checked: chosen }}
                  disabled={busy}
                  onPress={() => choose.mutate({ avatar: avatar.id })}
                  className={`rounded-full border-[3px] p-0.5 active:opacity-80 ${chosen ? 'border-primary' : 'border-transparent'}`}>
                  <Avatar drawing={avatar} size={64} />
                </Pressable>
              );
            })}
          </View>
        </Card>
      </Section>
    </Screen>
  );
}
