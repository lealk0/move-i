# 1.0.0-alpha01

- Phase 1 introduces the Android project, Classic palette, adaptive launcher icon, system splash, responsive navigation and GitHub debug workflow.
- Phase 2 adds bilingual demo browsing, search, title details, season selection, eight distinct episode illustrations, favorites, watched flags and appearance settings.
- This preview has no folder indexing, provider calls, video playback or theme importing. See docs/architecture.md for outstanding device checks.
- Phase 3 starts with a JVM filename parser for candidate titles, years, editions, seasons, linked episodes, specials and absolute numbering. It is not yet linked to device storage.

# 1.0.0-alpha02

Open Files / Archivos from the header. Choose a directory through Android's document picker. The new local index uses Room and reads names in nested folders on an IO dispatcher, separate from demo favorites. Reopen the app or tap Rescan to check storage again. Forget releases access and removes index rows only. This build does not play files or fetch metadata.

# 1.0.0-alpha03

Opt-in TMDB searches, encrypted read token, review and manual matching, episode-specific stills, offline metadata and artwork, local home shelf, Room migration 1 → 2. No playback yet.

# 1.0.0-alpha04

Filename-first search, calendar seasons, per-folder auto-scrape, manual confirmation across a series, targeted refresh, artwork selection and protected offline edits. Ambiguous results are kept for review. No video playback in this build.

# 1.0.0-alpha05

- Browse local series by folder, season and numeric episode order, including S1 EP1 naming.
- Extract and cache episode previews on device. Use season-level metadata and reuse confirmed series IDs.
- Test 300 episode descriptions with simulated provider responses and synthetic H.264 clips on Android.

# 1.0.0-alpha06

- Home and Series show a swipeable local collection with focused artwork, title logos when available, year, genre, overview and episode list. Switch titles by touch, mouse or directional focus.
- Keep the show even when a season or episode is missing. Look up missing Spanish summaries in English by season. Support manual episode descriptions.
- Test with a seeded offline emulator catalog and mocked TMDB responses. Live TMDB needs an individual token. Playback remains pending.

# 1.0.0-alpha07

- Extend local series artwork behind the system status area and the Move-i toolbar. Keep navigation controls inside safe insets.
- Scale title logos with available height and reserve room for episode actions. Exercise a transparent test logo and text-only title on the emulator.

# 1.0.0-alpha08

- Highlight episodes, saving and an expandable overview on local shows. Open the overview for artwork management and TMDB. Keep horizontal and vertical browsing positions when returning.
- Use the local catalog across Movies, Series, My list and Search after indexing. Search includes episode titles, year and genre. Save series and films on the device.
- Refresh panel spacing, artwork contrast, title pagination and navigation. Playback and automatic watch progress remain pending.

# 1.0.0-alpha09

- Blend the bottom of the series preview into the shelf with a gradual fade that reaches the theme background before the image ends. Keep the foreground controls and episode thumbnails sharp.

# 1.0.0-alpha10

- Open straight into a compact episode list. Switch seasons with a menu. Read the full series description separately in Details. Episode summaries use full width on phones and sit alongside the frame when space permits.
- Browse related local series and films by shared genres. Open a chapter sheet for the full plot, manual watched status and metadata editing. Spoiler protection respects watched episodes in this list.
- Use 16:9 home shelves with animated focus and hover. The integrated player is still pending.

# 1.0.0-alpha11
- Responsive 16:9 shelves with contextual title, year and episode count or runtime.
- Animated focus, hover and press, synchronized selection and softer artwork fades.
- Lighter controls retain 48 dp touch targets.
