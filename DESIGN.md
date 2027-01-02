# Dua Gen AI design system

**Botanical Glass (Light) + Smoked Obsidian Glass (Dark).** Locked by the owner on 25 Dec 2026; it replaces Quiet Luxury. The light values are the owner's "Warm saaf" pick of 2 Jan 2027.

This file holds the palette and the core rules. The rules for single components are in `docs/DESIGN.md`. The values live in code in `app/src/main/java/ai/duagenai/design/core/designsystem/Color.kt`, and `scripts/check-agents-md.mjs` checks that every hex below is there.

## Light: Botanical Glass

| Role | Value |
| --- | --- |
| Canvas | `#F3EFE6` Oat Beige |
| Cards, elevated and frosted surface | `#FFFFFF`; glass at 72%, safe 88%, high contrast 96% |
| Muted container (tiles, tracks, search) | `#E9E4D8` |
| Hairline border | `#D1C9B8` |
| Strong border | `#6A726B` |
| Primary and action | `#14452F` Deep Forest Green |
| On-primary | `#FFFFFF` |
| Soft container, selected dock tab | `#DCE8DF` Earthy Sage |
| User bubble | `#C9DACE`, a step deeper than the soft container so it stands out on the canvas |
| Primary ink | `#1A1F1A` |
| Secondary ink | `#4A524A` |

## Dark: Smoked Obsidian Glass

Dark surfaces are neutral, with no green wash. Green is a micro-accent of about 5% of a screen.

| Role | Value |
| --- | --- |
| Canvas | `#0E0F10` |
| Elevated card | `#181A1C` |
| Frosted glass | `#181A1C` at 68%, safe 88%, high contrast 100% |
| User bubble, soft and inactive container | `#232629` |
| Active high-contrast tile and action | `#F4F2EE` with `#111314` ink |
| Micro-accent (primary) | `#52C488` with `#0E0F10` on-primary |
| Primary ink | `#F4F2EE` |
| Secondary ink | `#9A9DA1` |
| Hairline border | `#2A2D31` |
| Strong border | `#7E8287` |
| Error | `#FFB4AB` with `#690005` on-error |

In dark, the soft container and the inactive container are the same `#232629`. A selected or unread item must therefore also differ by its ink (`#52C488`), a border or its label, never by the fill alone.

## Glass

- **Hybrid Glass:** backdrop blur only on floating chrome and Everything Hub tiles. Chat threads and reading lists stay matte.
- Floating glass chrome has a 1dp specular rim (`glassRim()`) that is brightest at the top left and fades out: `rgba(255, 255, 255, 0.72)` in light, `rgba(255, 255, 255, 0.20)` in dark.
- With high-contrast text or reduced motion the glass uses its high-contrast fill and the rim becomes a plain hairline border.

## Type and touch

- Lato (`400` to `900`) for every role, JetBrains Mono (`400`, `500`) for code. Both are bundled.
- No label is smaller than `12sp`.
- Every touch target is at least `48dp × 48dp`.
- Text meets WCAG AA (4.5:1), borders that carry meaning meet 3:1, in both themes.
