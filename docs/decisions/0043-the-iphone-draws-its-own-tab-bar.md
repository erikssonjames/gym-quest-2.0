# 43. The iPhone draws its own tab bar

The tab bar was drawn by the app and looked the same everywhere. On an iPhone with iOS 26 the bars
of other apps are Liquid Glass, which only the system can draw, and the app goes to the App Store
first.

**Decision.** On an iPhone the tabs are Expo Router's `NativeTabs`, the system's own bar
(`(tabs)/_layout.ios.tsx`). Android and the browser keep the bar the app draws (`(tabs)/_layout.tsx`).
Which tabs there are and what is marked on them is the same for both, in `src/navigation/tabs.ts`.

- **The system decides how the bar looks:** its height, its background, and the colour of a tab that
  is not open, because glass changes with what is behind it. The app gives it one colour, `primary`,
  for the tab that is open.
- **The icons are SF Symbols,** the one exception to icons coming from `app-icon.tsx`. The native bar
  cannot draw the app's SVG icons.
- **The marks are the system's badges.** A number stays a number, and an empty badge is the dot. All
  badges have the system's red: a reward to claim is not violet on the iPhone's bar, because the
  colour of a badge there belongs to the whole bar and not to a tab.
- **`Screen` keeps its own distance to the edges.** Inside a tab the safe area includes the bar, so
  the distance the system would add to a scroll view is switched off (`disableAutomaticContentInsets`).

**Why not the others.** Glass drawn behind the app's own bar (`expo-glass-effect`) would imitate what
the system does properly, with its movement and its accessibility settings. The native bar on Android
would be a change nobody asked for, and in the browser it has no icons. Native headers with a glass
back button would touch every screen; that can be decided once the bar has been seen on a phone.

**Consequence.** The browser no longer shows what an iPhone does here: the bar has to be looked at in
Expo Go or a build. All five tabs are also drawn at the start, not when they are first opened, so what
a tab does on being looked at must ask `useIsFocused`, as `useSeeing` does.
