import { useMutation } from '@tanstack/react-query';
import { View } from 'react-native';

import { useMe, useRemovePicture, useSetPicture } from '@/auth/api';
import { pickPicture } from '@/media/pick';
import { PlayerAvatar } from '@/social/player-avatar';
import { iconFor } from '@/ui/app-icon';
import { Gallery } from '@/cosmetics/gallery';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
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
  const busy = pick.isPending || remove.isPending;

  return (
    <Screen>
      <ScreenHeader
        title="Customize profile"
        subtitle="Tap a portrait or level card to try it on before equipping it."
        backTo="/profile"
      />

      <View className="items-center">
        <PlayerAvatar animated player={user} size={128} />
      </View>

      <ErrorNotice error={pick.error ?? remove.error} />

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

      <Gallery user={user} />
    </Screen>
  );
}
