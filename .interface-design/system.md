# FocusLock Design System

## Direction & Feel
- **Domain:** Chronometer / Focus Sanctuary — calm discipline, quiet structure, zero visual noise.
- **Color Distribution:** ~60% deep neutral canvas, ~30% stepped tonal surfaces, ~10% intentional single accent (`primary`) + semantic alerts (`#D97706` amber warning, `#EF4444` over-limit red).
- **Depth Strategy:** Tonal surface shifts + whisper-quiet low-opacity borders (`7%` white in dark/AMOLED, `10%` black in light) instead of loud accent outlines or heavy drop shadows.

## Surface Elevation Scale
- **Dark / AMOLED:**
  - `background` (canvas): `#07090B` (Dark) / `#000000` (AMOLED)
  - `surface` (primary cards): `#0E1217` (Dark) / `#0A0D10` (AMOLED)
  - `surfaceVariant` (nested pills/chips): `#171C24` (Dark) / `#14181E` (AMOLED)
  - `outlineVariant` (whisper border): `Color.White.copy(alpha = 0.08f)`
- **Light:**
  - `background` (canvas): `#F6F8FA`
  - `surface` (primary cards): `#FFFFFF`
  - `surfaceVariant` (nested pills/chips): `#EEF2F6`
  - `outlineVariant` (whisper border): `Color.Black.copy(alpha = 0.09f)`

## Spacing & Radius Scale
- **Base unit:** `4.dp` (`6.dp` micro, `12.dp` component, `16.dp` section, `20.dp` screen horizontal).
- **Concentric Radii:**
  - Modals / Hero Card: `24.dp` (`20.dp` padding) -> nested children `12.dp`–`14.dp`.
  - Standard Section Cards: `20.dp` (`18.dp` padding) -> nested chips `10.dp`.
  - Pills / Status Badges: `999.dp`.

## Typography & Hierarchy
- **Dynamic Figures:** Always use `fontFeatureSettings = "tnum"` (Hero timer, Pomodoro countdown, Countdown screen, Streak badge).
- **3-Tier Contrast:** Primary value (`onSurface`, `Bold/SemiBold`), Secondary label (`onSurfaceVariant`, `Medium`), Muted metadata (`onSurfaceVariant.copy(alpha = 0.72f)`).
