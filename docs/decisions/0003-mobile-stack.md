# 3. Expo, React Native Reusables and TanStack for the app

> The component library and styling engine chosen here were replaced by
> [decision 13](0013-gluestack-on-uniwind.md). The rest stands.

**Decision.** The app is an Expo project (Expo Router, TypeScript) for iOS and Android. UI components
come from React Native Reusables, styled with NativeWind. TanStack Query manages server state and
TanStack Form manages forms. There is no web frontend; admin screens are part of the app.

**Why.** The brief asked for shadcn, but shadcn/ui is built on Radix and the DOM and does not run on
React Native. React Native Reusables is its port: the same copy-the-component-into-your-repo model,
on NativeWind and rn-primitives. Expo lets a Windows machine ship iOS through cloud builds.

**Consequence.** Components live in `mobile/src/ui` and are ours to change. iOS builds need EAS and an
Apple Developer account.
