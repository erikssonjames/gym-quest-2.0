# Design system

The GymQuest design system is the reference for how the app looks and reads: colour, type, spacing,
shape, icons, the reward layer and the wording. It is kept as a design-system artifact in Claude
("GymQuest"), where its tokens and components can be browsed with live previews:
<https://claude.ai/artifact/1toXjkeGRT6MrwrC3Ld9WT>. This page says where each part of it lives in the
code. [Decision 13](decisions/0013-gluestack-on-uniwind.md) explains the libraries.

## Where things are

| Part | In the code |
|---|---|
| Colours, both themes | `mobile/src/global.css`, under `@variant light` and `@variant dark` |
| Radius | `mobile/src/global.css`, under `@theme` |
| Type scale | the variants of `Text` in `mobile/src/ui/text/styles.tsx` |
| Components | `mobile/src/ui/` |
| Icons | `mobile/src/ui/app-icon.tsx` |

## Colour names

The design system names colours by role. The code uses the names gluestack-ui components expect, so a
component copied from gluestack works without renaming. A colour utility is the code name:
`bg-primary`, `text-muted-foreground`, `border-input`.

| Design system | Code | Used for |
|---|---|---|
| `bg` | `background` | the screen behind every card |
| `surface` | `card`, `popover` | cards, inputs, dialogs |
| `surfaceAlt` | `secondary`, `muted`, `accent` | secondary button, tracks, neutral tiles |
| `text` | `foreground` | titles, headings, body copy |
| `textMuted` | `muted-foreground` | metadata, labels, placeholders |
| `border` | `border` | the hairline around cards |
| `borderStrong` | `input` | the edge of an input or other control |
| `primary`, `primaryText`, `primarySoft` | `primary`, `primary-foreground`, `primary-soft` | the one main action, the active tab |
| `xp`, `xpText`, `xpSoft`, `xpBright` | `xp`, `xp-foreground`, `xp-soft`, `xp-bright` | XP, levels, badges, rewards |
| `success`, `successSoft` | `success`, `success-soft` | a claimed quest |
| `danger` | `destructive`, `destructive-foreground` | destructive actions, validation errors |

## Sizes

Spacing uses Tailwind's 4px scale: `1`, `2`, `3`, `4`, `6` and `8` are the design system's `xs`, `sm`,
`md`, `lg`, `xl` and `xxl`. Cards are `rounded-lg`, buttons, inputs and icon tiles `rounded-md`, chips
and bars `rounded-full`. Buttons and inputs are `h-13` (52px); list rows are at least `min-h-16`.

## Rules for screens

- Wrap a screen in `Screen`, start it with a `ScreenHeader`, and group the rest in `Section`s.
- Text goes through `Text` with a `variant`. A screen does not set a font size or weight.
- A colour comes from a token class. No hex values and no Tailwind palette colours (`bg-red-500`).
- An icon is asked for by meaning: `<AppIcon name="email" />`, `<IconTile name="phone" />`. Add the
  meaning to `app-icon.tsx` first.
- A form field is a `TextField` or a `CodeInput` bound to a TanStack Form field; the button that sends
  the form is a `SubmitButton`.
- A destructive action is confirmed in an `AlertDialog`.
- Check a new screen in both themes.

## Adding a gluestack component

gluestack's installer stalls on Windows, so copy by hand: take the component's folder from
`apps/starter-kit-expo-uniwind/components/ui/` in <https://github.com/gluestack/gluestack-ui>, put it
in `mobile/src/ui/<name>/`, change `@/components/ui/` imports to `@/ui/`, install the packages it
imports, and restyle its `tva` definitions to the tokens above.
