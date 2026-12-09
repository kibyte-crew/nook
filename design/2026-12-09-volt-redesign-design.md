# Volt: Nook UI redesign

**Date:** 2026-12-09 · **Status:** approved 2026-12-09 · **Size:** project

## Why

The current app feels simple. Nook should look modern and distinctive, with one designed look instead
of a choice of themes. A choice of accent colour stays.

## Goals

- Every screen in one style, "Volt": near-black, electric lime, tall condensed headings, mono labels.
- Feels quick: short motion, immediate response to a press.
- Photos and videos get most of the screen.

**Not goals:** new features (one exception: the thumbnail strip in the viewer; some pages are regrouped), a light mode, changes
to storage, backup, security or processing, and updating the website or its screenshots.

**This would be a failure if:** it looks like the old app recoloured, large libraries scroll worse than
today, or any current action becomes harder to find or disappears.

## Visual reference

Local mockups, not committed. Open in a browser:

- Every screen: `.superpowers/brainstorm/72333-1796768214/content/volt-final-tabs.html`

The mockups set the look. Where this document differs from them, this document wins.

## The look

| Role | Value |
|---|---|
| Background | `#050505` |
| Raised surface (bars, buttons, sheets) | `#171715` |
| Dividers / outlines | `#1E1E1B` / `#33332F` |
| Text / secondary text | `#F4F4EE` / `#8A8A82` |
| Accent / text on accent | user's choice (below) / `#000000` |
| Destructive | `#FF5C4D` |
| Warning (not backed up) | existing amber |

**Accent colours.** Six, all light enough for black text: Lime `#D4FF3F` (default), Cyan `#3FE8FF`,
Orange `#FF9F2E`, Pink `#FF6FD0`, Violet `#B99CFF`, White `#F4F4EE`. Wherever this document or the
mockups say lime, use the chosen accent. Destructive and warning colours never change. A change applies at
once. Everyone starts on Lime after updating; the old accent setting is not carried over.

- **Headings:** Barlow Condensed ExtraBold, uppercase. Screen titles about 36sp, hero numbers up to 64sp.
- **Labels, counts, metadata:** JetBrains Mono, uppercase, letter-spaced, never below 11sp.
- **Body and explanatory text:** system font, sentence case.
- Both new fonts are bundled under the SIL Open Font License, with their licence texts.
- Uppercase is applied when drawing. `strings.xml` stays in sentence case, and screen readers must not
  spell words out letter by letter.
- **Shapes:** pill buttons, 8dp photo corners, 12 to 22dp panels. No glass, blur, glow or gradients.
  The only shading is the scrim that keeps viewer controls readable.
- **Motion:** 180 to 260ms, quick to start with a slight overshoot. Titles rise, rows and sheets slide
  in, buttons shrink a little while held. Grid cells animate on first entry to a screen only, not while
  scrolling. The system "Remove animations" setting turns it all off.
- Text must stay readable and unclipped at the largest system font size.

## Removed

Theme, glass tint and font settings, and the old accent sets, from Settings and onboarding, along with the code
that draws them and the five old fonts. Saved values are simply no longer read. The **app icon colour
picker** is gone too: the launcher icon is one Volt icon that follows the accent colour (it switches once
Nook is left, since changing it restarts the app). **Disguise** stays; it is not a theme.

## Screens

Day headings below mean library D's pattern: a large lime number, small mono text beside it, then tiles.

**Onboarding.** The same four pages and Skip/Next. The first page gets a photo-tile collage made from art
bundled with the app (never the user's photos) and keeps the restore card. The preferences page keeps
default quality.

**Unlock (fingerprint or screen lock).** Huge "LOCKED." and a large lime slab button. The four protection
tiles of today's screen are removed. The failed-attempt message shows under the heading. This screen never
shows the user's photos.

**PIN (unlock and set/change).** Centred title, six bar segments, round keys. No fingerprint key, since that
is a separate step. Wrong PIN, lockout countdown and key-unavailable messages replace the title, in the
destructive colour.

**Library.** "LIBRARY" title with censor and sort buttons, filter chips below. The header hides on scroll as
today. The activity button still appears when work is running, and the Drive-full banner stays. No item
count or sync line in the header; backup badges on cells stay.

- Sorted by date taken or added as today, each day has a heading: day number, "MON · WEEKDAY", item count.
  The year is added outside the current year.
- Tile layout follows the day's item count: 1 full width; 2 halves; 3 one large and two small; 4 one full
  width and three small; 5 or more an even three-across grid.
- Those shapes apply at three columns. Pinching to another column count, and sorting by size, give an even
  grid.
- Pinch to resize, drag to select, the fast scroller and size captions keep working.

**Selecting (library).** "SELECT" title with back and select-all. Day headings show "2 OF 3 SELECTED". A
bottom tray shows thumbnails of the chosen items, the total, and the same five actions. Selection inside
albums and Trash uses the same tray with their own actions.

**Sort and filter.** The sort button opens a full-screen list in huge words: show (all, photos, videos,
favourites) and sort by (date taken, date added, size), chosen words in lime. Choices apply immediately;
Done closes. The library's filter chips stay.

**Viewer.** Picture edge to edge; one tap hides or shows all controls.

- Top: back, large date with time beneath, details, ⋯.
- Bottom: album, favourite, delete.
- **Share and Save stay in ⋯**, as do rotate (photos) and loop (videos).
- **New:** a thumbnail strip of neighbouring items above the actions; tap or scroll to jump. Hidden for
  videos and in landscape.
- Videos: thick lime scrub bar with times, then rotate, back 10s, play/pause, forward 10s, mute.
- Swipe down to close, zoom, the open-from-grid animation, landscape layout and the Trash variant behave
  as today.

**Details.** Sheet headed by a large day number with month, year, weekday and time, then label and value
rows for every field shown today (including duration, location and name when present) and Compress.

**Slideshow.** Same behaviour, new close button and type.

**Albums.** One block per album: large lime item count, name, and a strip of up to four recent items. A
chosen cover shows as one wide image instead. Locked albums show a lock and no pictures. **Trash stays as
the last block**, with no pictures.

**Inside an album.** Title with back and ⋯, Slideshow and Add buttons, then photos grouped by day with
headings and shaped tiles. **This changes the order** to date taken, newest first.

**Settings.** One page: the title, a wide accent-coloured vault card (size, photos, videos, and the
compression savings bar and summary when anything has been compressed), a row of the six accent swatches
(tap to apply, chosen one ringed), then a four-tab switcher. Each tab shows its rows in rounded cards, with
switches in the row and short explanations kept. Rows open the same sheets and screens as today.

| Tab | Rows |
|---|---|
| Lock | **Lock:** fingerprint or screen lock; set, change, remove PIN; auto-lock; second PIN. **Privacy:** censor mode; allow screenshots |
| Storage | Google Drive backup; free up space; export; empty Trash after |
| Media | **Photos and video:** default quality; quality level; battery level for compression; default sort. **Look:** disguise |
| About | version; check for updates; update notifications; publisher; source code; licence; font licences |

The tabs scroll with the page, and the chosen tab is remembered while the app is open. Every rule that
hides or disables a row today still applies, including the decoy vault (no Storage tab, Disguise,
screenshots or update notifications; the Lock card holds only Change PIN) and phones without Google
services (no Free up space). A tab with nothing to show is not listed.

**Backup.** Large count of items safe in Drive ("n OF m" while uploading), the time of the last check, and
the three newest backed-up items, then every current row. Not-connected, unavailable and error states use
the same row and button styles.

**Export.** Three numbered steps: what, where, password.

**Trash.** Grouped by days left, fewest first, soonest in the destructive colour, with shaped tiles. When
Trash is never emptied, group by the day it was deleted. Tap previews and long-press selects, as today.

**Add from share.** Bottom sheet: count and size, previews, two quality cards (Original, Compressed) and
the add button, which asks for fingerprint or screen lock as today. Preparing, adding, done and error
states use the same style.

**Pick for album, Restore, "Replaced by another phone".** Same content and behaviour in the new style.

**Shared pieces.** Dialogs, menus, bottom sheets, snackbars, empty states, switches, text fields and
progress indicators are restyled once in the design system. The splash and window background become
`#050505`.

**Bottom bar.** Floating bar with Library, Albums, Settings icons and a lime Add button. Icons keep spoken
labels.

**Data.** No stored data changes. Some pages need small read-only lookups: per-day item counts, album items
by date taken, trash by deletion date, and the newest backed-up items.

## Approaches

| Approach | Trade-off |
|---|---|
| **Foundation first, then screen by screen (chosen)** | New colours, type and shared pieces, theming removed, then each screen. The app builds and runs after every step; screens look mixed until the end. |
| A second UI beside the old one, switched at the end | Never mixed, but duplicates about 14,000 lines and doubles every change meanwhile. |
| Recolour and refont only | Quick, but keeps today's layouts and would not match the mockups. |

The first was chosen by the builder as the how; nothing in it changes what you see at the end.

## Constraints

- Android 11 and newer, Jetpack Compose, no new libraries.
- Work on `main`. **Do not commit or push unless asked.** Do not release until every screen is done.
- Build on `5c227b7` (opt-in update notifications), which is already in `main`.
- This file lives in `design/` because `docs/` is published as the website.

## Checking it

`./gradlew ktlintCheck detekt lint testDebugUnitTest assembleDebug` passes, and every screen above is
looked at on an emulator or phone, including a large library, the largest font size and landscape viewer.

## Left to the builder

Component names and file layout, exact spacing, easing curves, how the day layouts fit into the paging
grid, and how the thumbnail strip loads and recycles thumbnails.
