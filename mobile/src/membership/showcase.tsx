import { useState } from 'react';
import { Pressable, ScrollView, View } from 'react-native';

import { useMe } from '@/auth/api';
import { portraits } from '@/cosmetics/catalog';
import { styles } from '@/cosmetics/styles';
import { useProgression } from '@/progression/api';
import { PlayerAvatar } from '@/social/player-avatar';
import { Card } from '@/ui/card';
import { LevelCard, RankSurface } from '@/ui/game/level-card';
import { LineChart } from '@/ui/line-chart';
import { Text } from '@/ui/text';

const heads = portraits.filter((p) => !p.level);
const cards = styles.filter((s) => s.premium);
const example = {
  level: 8,
  rank: { id: 'bronze', name: 'Bronze', level: 5 },
  nextRank: { id: 'iron', name: 'Iron', level: 10 },
  totalXp: 2000,
  xpIntoLevel: 200,
  xpForLevel: 500,
};

export function Showcase({ avatar, card }: { avatar?: string; card?: string }) {
  const { data: me } = useMe();
  const { data: stats } = useProgression();
  const [portrait, setPortrait] = useState(() => heads.find((p) => p.id === avatar) ?? heads[0]);
  const [style, setStyle] = useState(() => cards.find((s) => s.id === card) ?? cards[2]);
  const player = { id: me?.id ?? 'preview', face: { avatar: portrait.id } };

  return (
    <View className="gap-3">
      <LevelCard
        {...(stats ?? example)}
        cardStyle={style.id}
        identity={
          <View className="flex-row items-center gap-3">
            <PlayerAvatar player={player} animated size={72} />
            <View className="flex-1">
              <Text variant="heading" numberOfLines={1} style={{ color: '#fff' }}>
                @{me?.username ?? 'player'}
              </Text>
              <Text variant="label" style={{ color: style.look?.bar }}>
                {portrait.name} · {style.name}
              </Text>
            </View>
          </View>
        }
      />
      <Text variant="muted">
        {stats ? 'Preview only. Your equipped look stays the same.' : 'Preview with sample progress.'}
      </Text>
      <Text variant="label">Portraits</Text>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 10 }}>
        {heads.map((p) => (
          <Pressable
            key={p.id}
            accessibilityRole="button"
            accessibilityLabel={p.name}
            accessibilityState={{ selected: portrait.id === p.id }}
            onPress={() => setPortrait(p)}
            className={`rounded-full border-2 p-1 ${portrait.id === p.id ? 'border-primary' : 'border-transparent'}`}>
            <PlayerAvatar player={{ id: player.id, face: { avatar: p.id } }} size={56} />
          </Pressable>
        ))}
      </ScrollView>
      <Text variant="label">Level cards</Text>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 10 }}>
        {cards.map((s) => (
          <Pressable
            key={s.id}
            accessibilityRole="button"
            accessibilityState={{ selected: s.id === style.id }}
            onPress={() => setStyle(s)}
            className={`rounded-lg border-2 p-0.5 ${style.id === s.id ? 'border-primary' : 'border-transparent'}`}>
            <View className="h-20 w-36 justify-end overflow-hidden rounded-lg p-2">
              {s.look && <RankSurface look={{ ...s.look, sheen: false }} />}
              <Text variant="strong" style={{ color: 'white' }}>
                {s.name}
              </Text>
            </View>
          </Pressable>
        ))}
      </ScrollView>
    </View>
  );
}

const points = [60, 62.5, 65, 65, 67.5, 70, 72.5, 75].map((value, i) => ({ at: i * 7 * 86400000, value }));
const examples = ['Strength', 'Week', 'AI draft'] as const;

export function TrainingPreview() {
  const [tab, setTab] = useState<(typeof examples)[number]>('Strength');
  const [selected, setSelected] = useState(points.length - 1);
  return (
    <Card>
      <Text variant="label">Examples · fictional training data</Text>
      <View className="flex-row gap-1">
        {examples.map((name) => (
          <Pressable
            key={name}
            onPress={() => setTab(name)}
            accessibilityRole="tab"
            accessibilityState={{ selected: tab === name }}
            className={`min-h-12 flex-1 items-center justify-center rounded-lg ${tab === name ? 'bg-secondary' : ''}`}>
            <Text variant="strong" className={tab === name ? 'text-primary' : ''}>
              {name}
            </Text>
          </Pressable>
        ))}
      </View>
      {tab === 'Strength' ? (
        <>
          <Text variant="heading">Bench press · {points[selected].value} kg</Text>
          <Text variant="muted">Week {selected + 1} of 8. Touch the line to inspect each week.</Text>
          <LineChart
            points={points}
            unit="kg"
            formatTick={String}
            from="Week 1"
            to="Week 8"
            selected={selected}
            onSelect={setSelected}
            label={points.map((p, i) => `Week ${i + 1}, ${p.value} kilograms`).join('. ')}
          />
        </>
      ) : tab === 'Week' ? (
        <>
          <Text variant="heading">Three sessions this week</Text>
          <Text>
            You trained back on two days for a total of 14 sets. Last week you logged 10 sets in one session.
          </Text>
          <Text variant="muted">Example insight from comparing two weeks in Training analysis.</Text>
        </>
      ) : (
        <>
          <Text variant="heading">Upper body · 30 min</Text>
          <Text>“I have dumbbells and a bench. Give me a short upper body workout.”</Text>
          {['Dumbbell bench press · 3 × 8', 'One-arm row · 3 × 10', 'Seated shoulder press · 2 × 10'].map(
            (line) => (
              <Text key={line} variant="strong">
                {line}
              </Text>
            )
          )}
          <Text variant="muted">You can edit a draft before saving. This example uses no AI tries.</Text>
        </>
      )}
    </Card>
  );
}
