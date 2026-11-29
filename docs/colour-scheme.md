# Colour scheme

Naad follows YouTube Music's colour usage. This file records what YouTube Music actually does, how it was
measured, and how each colour maps onto Naad's theme. The theme itself is `ui/theme/Color.kt` and
`ui/theme/Theme.kt`.

## How it was measured

YouTube Music 9.47.52 was opened on the emulator (dark UI) on 2026-11-29. Colours were read **from screenshots**
by sampling the exact pixels of each element (background, text, icon, button, chip, bar), never estimated by eye.
Screens covered: Home (plain, and with a chip selected), Library, Search, Upgrade, an album page, Now Playing,
the Up next sheet, a song's overflow sheet, and an information bottom sheet.

Nothing was played, liked, saved, searched for or changed in the account while doing this.

Gaps, stated plainly: the **error** colour, the **active** state of shuffle/repeat, the disabled state and the
snackbar were not observed in YouTube Music. The snackbar value below comes from the sibling YouTube app.

## 1. The scheme as YouTube Music uses it

### Surfaces (darkest to lightest)

| Hex | Where it is used |
|---|---|
| `#000000` | The page behind every screen (Home, Library, Search, album pages, Now Playing's letterbox). `#030303` also appears where artwork fades out; treat them as the same colour |
| `#1A1A1A` | Search bar and the browse tiles on the Search tab |
| `#1D1D1D` | **Bottom navigation bar**; filter chips (unselected); the round and pill action buttons on an album page and Now Playing; the Audio/Video switch; the overflow sheet |
| `#212121` | Cards, and the **Up next sheet** |
| `#232323` | The information bottom sheet; the **mini player** card |
| `#2B2B2B` | The **current song's row** in Up next (a lighter row, not a coloured label) |
| `#343434` | The three tile buttons in the overflow sheet; the divider line |
| `#383838` | Chips that sit on an elevated sheet |
| `#393939` | A secondary button (next to a white primary one) |
| `#4A4A4A` | The unplayed part of the mini player's progress line; the selected Audio/Video segment |
| `#636363` | The grab handle at the top of a sheet |
| black at 60% | The scrim behind a sheet (`#F1F1F1` becomes `#606060`) |

### Text and icons

| Hex | Role |
|---|---|
| `#F1F1F1` | Titles, row titles, body text, icons and chip text (white at about 95%) |
| `#FFFFFF` | Icons and the brightest text (play button icons, the nav icons) |
| `#AAAAAA` | Secondary text: artist, play counts, times, the album summary line |
| `#909090` | Tertiary text: empty-state messages |
| `#BBBBBB` | Hint text in the search bar |
| `#BCBCBB` | An icon that is switched off (the headphones when Video is on) |
| `#0F0F0F` / `#131313` | Text and icons on a white or light surface |

### Accents

| Hex | Where it is used |
|---|---|
| **White `#FFFFFF` / `#F1F1F1`** | **The primary colour.** Every main action is a white shape with dark content: the Now Playing play button (white circle, `#030303` triangle), the album Play button (`#F1F1F1`, `#0F0F0F` triangle), pill buttons ("Find music & podcasts", "Got it", text `#131313`), the **selected chip** (white, `#0F0F0F` text), and **progress and seek bars** (the played part is white) |
| `#FF0033` | **Brand red: the logo only.** It appears nowhere else in the interface: not on buttons, bars, highlights or selected states |
| `#3EA6FF` | Blue for links and the upgrade call to action, with `#0F0F0F` text on the button |
| `#3B3FFF` | The indigo promotional banner (white text) |
| `#F1F1F1` surface, `#0F0F0F` text | Tooltips |

### Components

| Component | Colours |
|---|---|
| Bottom navigation | Bar `#1D1D1D`. **Every** icon and label is white; the selected tab is shown by a **filled icon** (the others are outlines), not by a colour change and not by a pill |
| Mini player | (Naad now uses Media3's `MiniController`, which takes Material's Card colours, not these.) Rounded card `#232323`; title `#F1F1F1` (scrolls when long); artist `#AAAAAA`; play and cast icons white; progress line 3 px, **white** over `#4A4A4A` |
| Filter chip | Unselected `#1D1D1D` with `#F1F1F1` text (about white at 11% over a coloured backdrop); **selected: `#FFFFFF` with `#0F0F0F` text** |
| Outline pill ("Play all") | No fill, border about white at 20%, text `#F1F1F1` |
| Primary button | White, text `#131313` |
| Secondary button | `#393939` (or `#3D3B3E`), text white |
| Round action buttons | `#1D1D1D` circle, `#F1F1F1` icon |
| Now Playing | Black; progress bar 10 px, played white, track `#1D1D1D`; times `#AAAAAA`; skip, shuffle and repeat icons white; action pills `#1D1D1D` with `#F1F1F1` content |
| Up next sheet | `#212121`; current row `#2B2B2B`; drag handles white; subtitles `#B5B5B5` |
| Overflow sheet | `#1D1D1D`; tile buttons `#343434`; divider `#343434`; text `#F1F1F1`; subtitle `#AAAAAA`; scrim black at 60% |
| Search bar | `#1A1A1A` filled pill, no outline; hint `#BBBBBB`; icons white |
| Home backdrop | A colour-and-photo wash behind the top of the screen that follows the content and fades to black by roughly the middle of the screen; everything below it is on black |

## 2. How that maps onto Naad

| Naad (Material 3 role or component) | Value | YouTube Music role |
|---|---|---|
| `background`, `surface`, `surfaceContainerLowest` | `#000000` | Page |
| `onBackground`, `onSurface` | `#F1F1F1` | Titles, text, icons |
| `surfaceContainerLow` | `#1A1A1A` | Search bar, tiles |
| `surfaceContainer` | `#1D1D1D` | Navigation bar, chips, pills, menus |
| `surfaceContainerHigh` | `#212121` | Queue sheet, cards |
| `surfaceContainerHighest` | `#2B2B2B` | The current row in the queue |
| `surfaceVariant` | `#1D1D1D` | Artwork placeholders |
| `onSurfaceVariant` | `#AAAAAA` | Secondary text |
| `outline`, `outlineVariant` | `#909090`, `#343434` | Tertiary text and borders; dividers |
| **`primary` / `onPrimary`** | **`#FFFFFF` / `#0F0F0F`** | **White primary actions** |
| `primaryContainer` | `#393939` | Secondary button (with white text) |
| `secondary` | `#AAAAAA` | Secondary text and icons |
| `secondaryContainer` | `#4A4A4A` | The progress line's track; switch selection |
| `tertiary` | `#3EA6FF` | Links and calls to action |
| `inverseSurface` / `inverseOnSurface` | `#F1F1F1` / `#0F0F0F` | Tooltips and the snackbar |
| Brand red `#FF0033` | The logo and launcher icon **only** | Brand |

Where Naad deliberately follows a specific rule:

- **Red is never a UI colour.** Liked hearts, selected states, the current song, bars and buttons are white or grey. The
  current song in the queue is a lighter row.
- **Selected tab = filled icon**, all labels white, no pill.
- **Selected chip = white with black text.**
- **Progress and seek bars are white** (the mini player's track is `#4A4A4A`, the full player's `#1D1D1D`).
- **Primary buttons are white** with dark text; the secondary one is `#393939`.

Not copied: the dynamic photo backdrop on Home. (An earlier YouTube Music variant drew the mini player as a full-width
strip in `#1D1D1D`, the same as the navigation bar; Naad follows the later floating-card variant.)

## Where Naad uses a theme role instead of the exact measured value

Components take colours from the Material 3 roles in `Theme.kt`, never from raw hex values, so two measured colours are
mapped to the nearest role:

| Measured | Where | Naad uses |
|---|---|---|
| `#232323` | Mini player card | `surfaceContainerHigh` (`#212121`), the same step as the queue sheet |
| `#BBBBBB` | Search bar hint | `onSurfaceVariant` (`#AAAAAA`), the secondary text colour |

The translucent controls over the player's artwork backdrop are the on-surface colour at the alphas in `BackdropOverlay`
(9%, 18% and 30%).
