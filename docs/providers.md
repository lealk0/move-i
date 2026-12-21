# TMDB · optional metadata

In **Files → Connect TMDB** or **Settings → Integrations · TMDB**, enter an API Read Access Token from [TMDB API settings](https://www.themoviedb.org/settings/api). Tap Test and save. This is the bearer token, not the short v3 API key. Never post credentials in issues, source, build settings or logs. No app-wide token is provided.

The app tests the credential before encrypting it with a device-local Android Keystore key. Test connection checks an existing token. Disconnect removes the saved credential and leaves downloaded details available. App data removal also removes artwork and the index.

## Search behavior

- Local scanning stays offline unless auto-scraping was enabled for that folder. Select one file to edit the search title, type and TV numbering. Choose a candidate from the first results page to confirm the link.
- Scrape library asks for confirmation and searches available files in all authorized folders, including personal titles. Do not run it if titles are private. Movie years and episode numbers are checked locally. A lookup sends the parsed title and language. Additional requests use TMDB IDs, season numbers and image paths. Raw document URIs, complete directory paths and video bytes are not uploaded.
- Ranking folds accents, case and punctuation. A unique exact title can match without a year. With a matching year, a near match also needs a long title, comparable digits, a score of at least 90 and an eight-point lead. Multi-page results and unverified season numbers require review.
- Matched records are skipped unless refreshed. Use Manual search for a new match, or Remove metadata to unlink a record. Removing a folder deletes its metadata rows. Shared artwork files remain in private app storage. A renamed item with a reused document ID should be checked manually.
- The language follows the app for new searches. A missing translation or missing image may leave a field empty. Episode previews come from the local video and are cached as JPEGs. Spoiler protection hides them. For combined files, preview positions assume equal episode durations.
- One sequential queue pauses 150 ms between requests, caches recent pages during each operation and stops on HTTP 429. Retry later manually. A cancel may wait for the current network call. Downloads use fixed HTTPS hosts, redirects disabled, and separate unauthenticated image requests.

## Attribution and licensing

This product uses the TMDB API but is not endorsed or certified by TMDB.

The TMDB mark in assets/tmdb.svg is the [official blue short logo](https://www.themoviedb.org/about/logos-attribution). TMDB's noncommercial developer terms require attribution. Obtain appropriate commercial rights before monetization. Check current [FAQ](https://developer.themoviedb.org/docs/faq), [authentication](https://developer.themoviedb.org/docs/authentication-application) and [limits](https://developer.themoviedb.org/docs/rate-limiting) before release.

The automated tests use fixtures and dummy credentials. Test a real account on a device by linking a known movie and a numbered episode, reopening offline and then disconnecting. Do not share screenshots of credentials.

## Alpha 04 workflow

Files → Connect TMDB → select a folder's Scrape action or Scrape library. Pick posters and backdrops for the batch. Metadata is always included. Refresh reuses existing provider IDs and downloads changed artwork paths. Already cached files are reused. The auto switch is per folder, initially off, and independent of the batch image selection. It requests missing matches and all available imagery on startup and rescans. Stop auto, Forget and Disconnect turn it off.

Tap a file for Scrape, Re-scrape, Manual search, Edit metadata, Change poster, Change backdrop and Remove metadata. Local edits work offline. Custom fields are retained on refresh. Remove metadata clears them too, leaving the original file intact. A later automatic scan may match that file again.

For series, a manual selection can also fill missing episodes with the same parsed series title, year and directory in the same root. Season subfolders are treated as siblings. This mapping lasts while the confirmed file is indexed. Conflicting IDs require review. Absolute episode numbers need a season confirmation. No episode-order conversion is assumed. Files with no year depend on title uniqueness in the provider response. Verify likely remakes manually.

## Series folders

Place each series in a folder named after the show, optionally adding its premiere year. For example, use `Orion (2025)/S1 EP2.mp4` and `Orion (2025)/S1 EP10.mp4`. Season folders are optional. The Series screen sorts numbers numerically. A confirmed show ID allows Move-i to reuse one season response for every locally available episode in that season. Missing numbers never shift descriptions onto other files. Use Refresh for newly aired episodes missing from a cached season. Playback is pending.

## Series previews

Swipe the large image or select another poster to preview it. Episodes opens the complete synopsis and local seasons. Connect TMDB, then tap the TMDB refresh button on a series to retrieve its art and descriptions. This is also how to update old matches. Use Details for ambiguous matches or offline edits. Spoiler protection hides episode plots and local frames.

Series requests include the image catalog for logos and language-neutral backdrops. When Spanish text is missing, Move-i may request one English copy of the relevant series or season. Missing chapters retain their original episode numbers. No episode images are requested from the provider.
