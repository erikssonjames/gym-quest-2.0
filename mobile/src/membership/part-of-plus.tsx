import { router } from 'expo-router';

import type { IconName } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { EmptyState } from '@/ui/states';

type PartOfPlusProps = {
  icon: IconName;
  /** What it is, as the start of a sentence: `Training analysis`. */
  what: string;
  /** What it does, in one line. */
  line: string;
};

/**
 * What stands in the place of something only members get, for somebody without HeroWeight Plus. It
 * is for screens that are opened on purpose, and only where Plus is on offer (`shown`).
 */
export function PartOfPlus({ icon, what, line }: PartOfPlusProps) {
  return (
    <>
      <Card size="flush">
        <EmptyState icon={icon} title={`${what} is part of HeroWeight Plus`} line={line} />
      </Card>
      <Button variant="secondary" onPress={() => router.push('/plus')}>
        <ButtonText>See HeroWeight Plus</ButtonText>
      </Button>
    </>
  );
}
