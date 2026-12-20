export type Portrait = { id: string; name: string; source: number; level?: number };

// Metro resolves bundled artwork at build time. Keep these out of the default avatar hash.
export const portraits: Portrait[] = [
  { id: 'inferno', name: 'Inferno', source: require('../../assets/portraits/inferno.webp') },
  { id: 'glacier', name: 'Glacier', source: require('../../assets/portraits/glacier.webp') },
  { id: 'ronin', name: 'Ronin', source: require('../../assets/portraits/ronin.webp') },
  { id: 'astral', name: 'Astral', source: require('../../assets/portraits/astral.webp') },
  { id: 'titan', name: 'Titan', source: require('../../assets/portraits/titan.webp') },
  { id: 'phantom', name: 'Phantom', source: require('../../assets/portraits/phantom.webp') },
  { id: 'solar', name: 'Solar', source: require('../../assets/portraits/solar.webp') },
  { id: 'cyber', name: 'Cyber', source: require('../../assets/portraits/cyber.webp') },
  { id: 'wildheart', name: 'Wildheart', source: require('../../assets/portraits/wildheart.webp') },
  { id: 'abyss', name: 'Abyss', source: require('../../assets/portraits/abyss.webp') },
  { id: 'storm', name: 'Storm', source: require('../../assets/portraits/storm.webp') },
  { id: 'ember-fox', name: 'Ember Fox', source: require('../../assets/portraits/ember-fox.webp') },
  { id: 'ironheart', name: 'Ironheart', source: require('../../assets/portraits/ironheart.webp'), level: 5 },
  {
    id: 'trailblazer',
    name: 'Trailblazer',
    source: require('../../assets/portraits/trailblazer.webp'),
    level: 10,
  },
  { id: 'champion', name: 'Champion', source: require('../../assets/portraits/champion.webp'), level: 20 },
  { id: 'sentinel', name: 'Sentinel', source: require('../../assets/portraits/sentinel.webp'), level: 30 },
  { id: 'vanguard', name: 'Vanguard', source: require('../../assets/portraits/vanguard.webp'), level: 50 },
  { id: 'summit', name: 'Summit', source: require('../../assets/portraits/summit.webp'), level: 75 },
];

export function portraitFor(id?: string) {
  return portraits.find((item) => item.id === id);
}
