# Design — Personal Finance App

A locked design system for this app ("Sapphire Ledger" — studied-DNA from
https://www.chase.com, applied as a dark register). Every page redesign reads
this file before emitting code. Do not regenerate per page — extend or amend
this file when the system needs to grow.

## Provenance
Extracted 2026-07-03 from https://www.chase.com as a public reference for the
user's own app. DNA only: palette bands, type face (Open Sans — freely
licensed, served by chase.com itself), pill CTA language, flat surfaces.
No proprietary assets (logo, marks, imagery) copied. Tokens are exact
(extracted from source HTML/CSS); rhythm was not extracted (URL-mode blind
spot).

## Genre
modern-minimal (dark register)

## Macrostructure family
This is an app, not a marketing site. All routes are app pages.

- App pages (Home, Accounts, Goals): Workbench — sticky top bar, centered
  1120px content column, card grid. Pages vary only in grid composition.
- Auth page (Login): single centered card, max 400px.

## Theme
- `--color-paper`   oklch(17% 0.012 245)  — page canvas (rich black, #101820 band)
- `--color-paper-2` oklch(23% 0.05 260)   — card surface (deep navy)
- `--color-paper-3` oklch(27% 0.055 260)  — raised surface / toast
- `--color-field`   oklch(19% 0.035 258)  — input wells
- `--color-header`  oklch(21% 0.055 262)  — nav bar (deep navy, #041e42 band)
- `--color-ink`     oklch(97% 0.003 250)
- `--color-ink-2`   oklch(84% 0.01 250)
- `--color-muted`   oklch(66% 0.02 252)
- `--color-rule`    oklch(97% 0.003 250 / 0.10)
- `--color-accent`  oklch(55% 0.21 260)   — interactive blue (#0060f0 band)
- `--color-accent-deep` oklch(43% 0.13 253) — brand blue (#005eb8 band)
- `--color-focus`   oklch(78% 0.10 252)   — light blue for links/focus on dark
- `--color-pos`     oklch(72% 0.15 155)   — financial green (#128842 band, lifted)
- `--color-neg`     oklch(66% 0.19 25)    — negative money / danger
- Chart ramp (allocation bars, in `Accounts.js`): #0060F0 #005EB8 #4F90E8
  #8EC1F0 #0A4386 #B4D2F2 #002F6C — blues only.

## Typography
- One family everywhere: Open Sans (300 / 400 / 600 / 700)
- Display (h1): weight 300 (light), tracking −0.01em
- Titles (h2/h3, card titles): weight 600
- Body: weight 400; money amounts weight 600–700 with tabular-nums always
- Micro-labels / table headers: weight 600 uppercase, letter-spacing ≤ 0.08em
- Type scale anchor: --text-display = clamp(1.9rem, 1.3rem + 2.2vw, 2.9rem)
- Italic headers: never. Serif: never. Mono: none (legacy --font-mono aliases
  to Open Sans).

## Spacing
4-point named scale in `front-end/src/tokens.css`. Pages must use named tokens
(`var(--space-md)`), never raw values.

## Surfaces & depth
- Flat, solid card surfaces. No glassmorphism, no gradients on surfaces, no
  grain/noise textures, no glow shadows, no canvas decoration (fully flat).
- Borders: crisp 1px `var(--color-rule)` / `--color-rule-strong`.
- Header: solid `--color-header` navy bar (no blur/translucency), hairline
  bottom rule.
- Radii: cards/notices 8px, inputs 4px, buttons ALWAYS pill (999px).

## Motion
- Easing: cubic-bezier(0.16, 1, 0.3, 1) named `--ease-out`. Durations 140/220ms.
- Reveal pattern: one composed 220ms fade+6px rise per page container. No
  per-child stagger, no blur reveals.
- Reduced-motion fallback: everything collapses to instant.
- Transitions animate color/border/background only, plus translateY(1px) on
  button :active. No hover lifts on cards.

## Microinteractions stance
- Silent success where possible; inline notices over toasts.
- Focus: `outline: 2px solid var(--color-focus); outline-offset: 2px` — instant,
  never animated.
- Hover states shift background/border one step, nothing moves.

## CTA voice
- Primary: solid `--color-accent` blue PILL, white ink, weight 600, sentence
  case, roomy padding (11px 22px). No gradient, no glow, no text-shadow.
- Secondary/ghost: transparent pill with 2px `--color-rule-strong` border,
  hover border shifts to `--color-focus`.
- Destructive: transparent pill with red border + red ink, hover fills
  `--color-neg-soft`.
- Nav links: weight 600, drawn 2px underline on hover (`--color-focus`).

## Per-page allowances
- App pages MUST NOT use enrichment — function carries the page.
- Charts/allocation bars use the blue data ramp already defined in
  `Accounts.js` (`#4D8DFF …`); never introduce non-blue data colors except
  `--color-neg` for negative amounts.

## What pages MUST share
- The sticky hairline header (full-width, blur backdrop).
- The accent color and its restraint (≤ 5% of any viewport).
- Space Grotesk / Inter / JetBrains Mono roles exactly as above.
- The CTA voice and 8px control radius.
- Card chrome: `--color-paper-2` + 1px `--color-rule` + 12px radius.

## What pages MAY differ on
- Grid composition (2-col dashboard vs auto-fit card grids vs centered single
  column).
- Which card types appear (stat cards, ledgers, allocation bars, forms).

## Component ownership
`front-end/src/App.css` owns ALL component voice (buttons, inputs, selects,
cards, chips, tables, notices). Per-page CSS files are layout-only. Never
redefine `.btn`, `.input`, `.select`, `.chip`, `.progress` in page CSS.

## Exports

### tokens.css
The canonical token file lives at `front-end/src/tokens.css` (imported by
`index.css`). It also carries legacy aliases (`--blue`, `--line`, `--surface`,
…) that older class rules and inline styles reference — keep them mapped.
