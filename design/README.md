# design/

Shared design tokens, read by both the Android app and the web app. Owner: Dimple.

## Changelog

Every change to `tokens.json` gets a line here, newest first, so Chandan sees what moved.

- **Proposal 1 (task B2, not agreed yet):** first version of `tokens.json`, from design doc section 3. Adds dark-theme values, `onSecondary` and `outlineVariant`, and replaces the light `outline` with a darker value, because the design doc's own value fails its border contrast rule. See "Open points".

## What is here

| File | What it is |
| --- | --- |
| `tokens.json` | Colour roles for the light and dark themes, fonts, type scale, spacing, sizes, shapes, and the colour pairings to check for contrast. |

The tokens script, the JSON Schema and the contrast check script come with task C4. Until then the contrast check below was run once by hand against `tokens.json`.

## How to read `tokens.json`

- **Names** are Material 3 role names in camelCase, so the Compose theme can map them one to one and the CSS variables can follow them (`--color-primary` and so on).
- **Sizes are unitless.** Android reads them as dp (sp for text). The web converts with 16 = 1 rem, so text still scales with the browser's font setting.
- `type` has a size, a line height and a weight for each style. `font` names the two bundled typefaces: Noto Sans for Latin and Noto Sans Kannada for Kannada.
- `space`, `size` and `shape` hold the 4 dp grid steps, the touch targets and the corner radii.
- `shape.button` is the string `"full"`, meaning fully rounded. The design doc gives no number for it.
- `contrastPairs` lists each foreground and background role, with a kind: `text` needs 4.5:1, `icon` and `border` need 3:1. The same list is checked in both themes.

## Where each value comes from

| Group | From the design doc (section 3) | Proposed here |
| --- | --- | --- |
| Light colours | `primary`, `onPrimary`, `primaryContainer`, `secondary`, `surface`, `surfaceContainer`, `onSurface`, `onSurfaceVariant`, `tertiary`, `warningContainer`, `error`, `help` | `onSecondary` (#FFFFFF), `outline` (#80848A), `outlineVariant` (#C6C9CC, the design doc's old `outline` value) |
| Dark colours | none: the doc says "full dark theme from the same tokens" without values | every dark value |
| Type | sizes for the six styles, weights for titleMedium and labelLarge, line height 1.5 for body text (24 for bodyLarge) | line heights for the other five styles, and weight 400 for the rest (the Material 3 defaults) |
| Space and size | 4 dp grid, 16 side padding, 12 between cards, 24 between sections, 48 touch target, 72 record button | the names |
| Shape | card 12, bottom sheet top corners 28, chip 8, button fully rounded | the names |

## Contrast check (design doc section 15)

Rule: at least 4.5:1 for text, 3:1 for icons and borders, in both themes. Run on 6 December 2026 against `tokens.json` with the WCAG 2.1 relative-luminance formula: 22 pairings in each theme, 44 checks, **no failures**.

| Kind | Lowest light | Lowest dark | Needs |
| --- | --- | --- | --- |
| Text | 5.40 | 6.98 | 4.5 |
| Icon | 5.40 | 9.62 | 3.0 |
| Border | 3.48 | 4.64 | 3.0 |

The pairings cover every colour the design doc assigns a use to: body and secondary text on both surfaces, text on primary, secondary and the warning container, the "Edited by you" label colour, destructive and help accents as text and icons, and borders.

## Open points for the walkthrough

1. **The design doc's `outline` fails its own rule.** `#C6C9CC` ("card borders, dividers") against the `surface` background is 1.54:1, and 1.66:1 against `surfaceContainer`. Borders need 3:1. Proposal: `outline` becomes `#80848A` (3.48:1 and 3.76:1), and the old value stays as `outlineVariant` for dividers, which carry no meaning. Cards keep a soft look, but their borders get darker. Decides: Sandesh, who owns the design doc.
2. **The dark theme is entirely proposed.** The doc gives no dark values. Mine are warm near-black surfaces and lighter versions of each accent, all passing. Decides: Sandesh, and Chandan for how it looks on a device.
3. **Two colour roles are new:** `onSecondary` and `outlineVariant`. The doc names no colour for text on `secondary`.
4. **Chandan's question 5** in `docs/questions-android.md` asks for the path and top-level names. Proposal: `design/tokens.json` with the Material 3 role names, as above. Chandan confirms they work for the Compose theme.
5. **The Android theme must not use dynamic colour.** The current skeleton takes colours from the wallpaper on Android 12 and later. Once the theme reads this file, dynamic colour has to be off, or the tokens are ignored on most phones.
