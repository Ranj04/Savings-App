# Design — Personal Finance App

A locked design system for this app ("Cobalt Night"). Every page redesign reads
this file before emitting code. Do not regenerate per page — extend or amend
this file when the system needs to grow.

## Genre
modern-minimal (dark register)

## Macrostructure family
This is an app, not a marketing site. All routes are app pages.

- App pages (Home, Accounts, Goals): Workbench — sticky top bar, centered
  1120px content column, card grid. Pages vary only in grid composition.
- Auth page (Login): single centered card, max 400px.

## Theme
- `--color-paper`   oklch(13% 0.015 265)  — page canvas (blue-black)
- `--color-paper-2` oklch(16% 0.018 265)  — card surface
- `--color-paper-3` oklch(19% 0.02 265)   — raised surface / toast
- `--color-field`   oklch(10.5% 0.015 265) — input wells
- `--color-ink`     oklch(95% 0.008 255)
- `--color-ink-2`   oklch(80% 0.014 255)
- `--color-muted`   oklch(62% 0.02 258)
- `--color-rule`    oklch(95% 0.008 255 / 0.09)
- `--color-accent`  oklch(62% 0.19 262)   — electric cobalt, the only accent
- `--color-focus`   oklch(72% 0.14 258)
- `--color-pos`     oklch(80% 0.11 220)   — positive money (cyan)
- `--color-neg`     oklch(68% 0.17 22)    — negative money / danger

## Typography
- Display: Space Grotesk, weight 600–700, style normal, tracking −0.02em to −0.03em
- Body:    Inter, weight 400–600
- Mono:    JetBrains Mono, weight 400–500 — ALL money amounts, table headers,
  micro-labels (uppercase, letter-spacing ≤ 0.12em), tabular-nums always
- Type scale anchor: --text-display = clamp(1.9rem, 1.3rem + 2.2vw, 2.8rem)
- Italic headers: never. Serif: never.

## Spacing
4-point named scale in `front-end/src/tokens.css`. Pages must use named tokens
(`var(--space-md)`), never raw values.

## Surfaces & depth
- Flat, solid card surfaces. No glassmorphism, no gradients on surfaces, no
  grain/noise textures, no glow shadows.
- Borders: crisp 1px `var(--color-rule)` / `--color-rule-strong`. One hairline
  under the sticky header.
- Radii: cards 12px, inputs/buttons 8px, pills 999px.
- The only canvas decoration: a single quiet cobalt radial cast at the very top.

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
- Primary: solid cobalt fill, white ink, 8px radius, weight 600, no gradient,
  no glow, no text-shadow.
- Secondary/ghost: transparent, 1px `--color-rule-strong` border, hover gains
  `--color-accent-line` border.
- Destructive: transparent with red border + red ink (outline style), hover
  fills `--color-neg-soft`.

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
