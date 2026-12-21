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
