# Design System — Παλαιά Διαθήκη (Old Testament Reader)

## Philosophy
Editorial Orthodox reading experience built on **Material 3** with calm, paper-first surfaces, polytonic Greek typographic rigor, and zero visual clutter. No generic gradients, no decorative cards around every verse, and no persistent chrome blocking the text.

## Color Palettes (4 Reading Themes)

| Token | Paper (Default) | Sepia | Night | AMOLED |
|---|---|---|---|---|
| `background` | `#FAF7F2` | `#F4ECD8` | `#161618` | `#000000` |
| `surface` | `#F2ECE1` | `#E9DFC6` | `#202024` | `#111113` |
| `surfaceElevated` | `#FFFFFF` | `#F9F3E4` | `#28282E` | `#1A1A1E` |
| `ink` | `#1F1D1A` | `#2C241B` | `#E6E2DA` | `#DEDAD2` |
| `secondaryInk` | `#6B655C` | `#736452` | `#9A948A` | `#8E8980` |
| `divider` | `#E5DDD0` | `#DDD0B3` | `#2E2E35` | `#222228` |
| `accent` | `#8C2D2D` | `#7D3520` | `#D98272` | `#D98272` |
| `onAccent` | `#FFFFFF` | `#FFFFFF` | `#161618` | `#000000` |
| `highlightSurface` | `#F3E3DE` | `#E8D2C3` | `#332524` | `#2A1D1C` |

## Typography
- **Reading Body (Serif defaults):**
  - `Literata` (Regular, Italic, Medium, SemiBold, Bold) — Google Play Books editorial serif with full Greek polytonic support.
  - `Gentium Plus` (Regular, Italic, Bold) — Classical scholarly polytonic Greek typeface.
  - `Inter` (Regular, Medium, SemiBold, Bold) — Clean sans-serif option & UI chrome font.
- **Scale & Rhythm:**
  - Body size: `14sp` – `28sp` (default `18sp`)
  - Line height multipliers: `1.45x` (Compact), `1.65x` (Comfortable, default), `1.85x` (Airy)
  - Max reading column width: `680dp` centered
  - Horizontal margin: `20dp`–`24dp`
  - Verse numbers: discrete superscript (`0.72em`, `tabular-nums` / `tnum`, `accent` or `secondaryInk`)

## Layout & Navigation
- **Floating Bottom Navigation Bar:**
  - Centered pill (`RoundedCornerShape(28.dp)`), `12dp` above system navigation bar (`navigationBarsPadding()`), `1dp` hairline border (`divider`), subtle `6dp` elevation.
  - 4 Destinations: **Ανάγνωση**, **Βιβλία**, **Αναζήτηση**, **Βιβλιοθήκη**.
  - Touch targets: `>= 48dp` height and width.
  - **Immersive Scroll Behavior:** Fades & slides down smoothly on downward scroll in `ReaderScreen`; returns on upward scroll or single tap on reading canvas.
- **Commentary Switching:**
  - Segmented pill directly accessible in the reader header: **Κολιτσάρας** | **Τρεμπέλας** | **Ο΄** | **Παράλληλα**.
  - Preserves exact verse scroll index & offset when toggling.
