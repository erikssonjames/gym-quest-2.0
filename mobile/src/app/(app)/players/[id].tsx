import { useLocalSearchParams } from 'expo-router';

import { PlayerProfile } from '@/social/player-profile';

/**
 * Somebody's profile, opened from the feed, a list of players or a leaderboard: the same as the
 * player's own on the Profile tab, with the way back and, at the foot, the ways to report and block.
 */
export default function PlayerScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  return <PlayerProfile id={id} backTo="/feed" />;
}
