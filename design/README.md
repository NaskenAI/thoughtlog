# design/

Shared design tokens, read by both the Android app and the web app. Owner: Dimple.

## Changelog

Every change to `tokens.json` gets a line here, newest first, so Chandan sees what moved.

- **Task C4 (no token value changed):** added `tokens.schema.json`, the contrast check, the CSS script and a `design` CI job. Chandan: nothing changes for the Android build; the schema enforces the rules its Gradle task already has (colours as `#RRGGBB`, whole numbers only, light and dark with the same roles in the same order).
- **Proposal 1 (task B2, not agreed yet):** first version of `tokens.json`, from design doc section 3. Adds dark-theme values, `onSecondary` and `outlineVariant`, and replaces the light `outline` with a darker value, because the design doc's own value fails its border contrast rule. See "Open points".

## What is here

| File | What it is |
| --- | --- |
| `tokens.json` | Colour roles for the light and dark themes, fonts, type scale, spacing, sizes, shapes, and the colour pairings to check for contrast. |
| `tokens.schema.json` | The JSON Schema of `tokens.json`. |
| `scripts/validate.mjs` | Checks the file against the schema, and that light and dark list the same roles in the same order. |
| `scripts/check-contrast.mjs` | Fails when a pairing in `contrastPairs` is below 4.5:1 (text) or 3:1 (icon, border) in either theme. |
| `scripts/tokens-to-css.mjs` | Writes the CSS variables for the web app to `build/tokens.css` (not committed). Light is the default; dark applies with `data-theme="dark"` or the phone's dark setting. |
| `scripts/tokens.test.mjs` | Tests of the three scripts. |

### Run the checks

Node 26 (`.nvmrc`), then, from `design/`:

```bash
npm ci
npm run check   # schema, contrast and the script tests
npm run css     # writes build/tokens.css
```

CI runs the same commands in the `design` job on every change under `design/`.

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

Rule: at least 4.5:1 for text, 3:1 for icons and borders, in both themes. Run on 6 December 2026 against `tokens.json` with the WCAG 2.1 relative-luminance formula: 22 pairings in each theme, 44 checks, **no failures**. Since task C4 `npm run contrast` runs this check on every change to `design/`; it still reports 44 passing checks.

| Kind | Lowest light | Lowest dark | Needs |
| --- | --- | --- | --- |
| Text | 5.40 | 6.98 | 4.5 |
| Icon | 5.40 | 9.62 | 3.0 |
| Border | 3.48 | 4.64 | 3.0 |

The pairings cover every colour the design doc assigns a use to: body and secondary text on both surfaces, text on primary, secondary and the warning container, the "Edited by you" label colour, destructive and help accents as text and icons, and borders.

## Extra Material 3 roles and styles in the Android theme (proposed by Chandan)

Compose's Material 3 has more colour roles and text styles than `tokens.json` lists, and components read some of them by default. A role or style the theme leaves unset is filled from Material's baseline purple palette or default sizes. So the Android theme sets them all. Chandan proposes to fill them from the existing tokens, with **no new colours and no new sizes** (his comments on pull request 19). It is an Android-side mapping, not new entries in `tokens.json`.

| Compose colour role | Read by default for | Set to |
| --- | --- | --- |
| `background`, `onBackground` | the screen background (`Scaffold`) | `surface`, `onSurface` |
| `onPrimaryContainer` | text and icon on the "New entry" button | `onSurface` |
| `secondaryContainer`, `onSecondaryContainer` | selected chips, the pill behind the selected tab | `primaryContainer`, `onSurface` |
| `surfaceContainerLow`, `surfaceContainerHigh`, `surfaceContainerHighest` | bottom sheets, dialogs, filled cards | `surfaceContainer` |
| `inverseSurface`, `inverseOnSurface` | snackbars | `onSurface`, `surface` |

| Compose text style | Read by default for | Set to |
| --- | --- | --- |
| `labelMedium` | labels in the bottom navigation | `labelSmall` (12) |
| `bodySmall` | the small label and the line under a text field, such as the character counter | `labelSmall` (12) |
| `headlineSmall` | dialog titles | `titleLarge` (22) |

The other six Material styles keep Material's sizes, and all fifteen use the token font.

Contrast: every pairing this creates uses two colours that `contrastPairs` already checks together, `onSurface` with `surface`, with `surfaceContainer` and with `primaryContainer`. The lowest ratio among them is 7.42 (dark theme, `primaryContainer`) and the highest is 17.13. The inverse pairing has the same ratio as `onSurface` on `surface`. So the existing check still covers it.

Status: proposed, to confirm at the walkthrough. See open point 6.

## Open points for the walkthrough

1. **The design doc's `outline` fails its own rule.** `#C6C9CC` ("card borders, dividers") against the `surface` background is 1.54:1, and 1.66:1 against `surfaceContainer`. Borders need 3:1. Proposal: `outline` becomes `#80848A` (3.48:1 and 3.76:1), and the old value stays as `outlineVariant` for dividers, which carry no meaning. Cards keep a soft look, but their borders get darker. Decides: Sandesh, who owns the design doc.
2. **The dark theme is entirely proposed.** The doc gives no dark values. Mine are warm near-black surfaces and lighter versions of each accent, all passing. Decides: Sandesh, and Chandan for how it looks on a device.
3. **Two colour roles are new:** `onSecondary` and `outlineVariant`. The doc names no colour for text on `secondary`.
4. **Chandan's question 5** in `docs/questions-android.md` asks for the path and top-level names. Proposal: `design/tokens.json` with the Material 3 role names, as above. Chandan confirms they work for the Compose theme.
5. **The Android theme must not use dynamic colour.** The current skeleton takes colours from the wallpaper on Android 12 and later. Once the theme reads this file, dynamic colour has to be off, or the tokens are ignored on most phones.
6. **The extra Material 3 roles and styles.** Keep Chandan's mapping on the Android side, or add the roles and styles to `tokens.json` as real entries, for example if the web wants the same names. My recommendation: keep it Android-side, because the web's CSS variables use only the 15 roles. Decides: Dimple, with Chandan.

## Confirmations (task B2)

- [x] Chandan: the names and values work for the Compose theme (review on pull request 19, 7 December 2026).
- [ ] Open points 1, 2 and 6 are decided at the walkthrough, and the decisions are written here and in the changelog.
