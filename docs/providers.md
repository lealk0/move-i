# TMDB · optional metadata

In **Files → Connect TMDB** or **Settings → Integrations · TMDB**, enter an API Read Access Token from [TMDB API settings](https://www.themoviedb.org/settings/api). Tap Test and save. This is the bearer token, not the short v3 API key. Never post credentials in issues, source, build settings or logs. No app-wide token is provided.

The app tests the credential before encrypting it with a device-local Android Keystore key. Test connection checks an existing token. Disconnect removes the saved credential and leaves downloaded details available. App data removal also removes artwork and the index.

## Search behavior

- Local folder scans never initiate provider calls. Select one file to edit the search title, type and TV numbering. Choose a candidate from the first results page to confirm the link.
- Match missing asks for confirmation and searches available files in all authorized folders, including personal titles. Do not run it if titles are private. Movie years and episode numbers are checked locally. A lookup sends the parsed title and language. Additional requests use TMDB IDs, season numbers and image paths. Raw document URIs, complete directory paths and video bytes are not uploaded.
- Only a single exact normalized localized or original title with the expected year (movies) or verified season and episode numbers (TV) is accepted in a batch. Multi-page searches, missing years, ambiguous remakes, absolute numbering and unavailable episodes require review. Confirm individual matches to resolve these cases. An exact title is a heuristic and may still be incorrect.
- Existing records are skipped. Tap Change match for a new search, or Remove match to unlink a record. Removing a folder deletes its metadata rows. Shared artwork files remain in private app storage. A renamed item with a reused document ID should be checked manually.
- The language follows the app for new searches. A missing translation or missing image may leave a field empty. Individual episode stills are used where available. Turn off spoiler protection to see them. Local frame extraction and a cache cleanup UI remain future work.
- One sequential queue pauses 150 ms between requests, caches recent pages during each operation and stops on HTTP 429. Retry later manually. A cancel may wait for the current network call. Downloads use fixed HTTPS hosts, redirects disabled, and separate unauthenticated image requests.

## Attribution and licensing

This product uses the TMDB API but is not endorsed or certified by TMDB.

The TMDB mark in assets/tmdb.svg is the [official blue short logo](https://www.themoviedb.org/about/logos-attribution). TMDB's noncommercial developer terms require attribution. Obtain appropriate commercial rights before monetization. Check current [FAQ](https://developer.themoviedb.org/docs/faq), [authentication](https://developer.themoviedb.org/docs/authentication-application) and [limits](https://developer.themoviedb.org/docs/rate-limiting) before release.

The automated tests use fixtures and dummy credentials. Test a real account on a device by linking a known movie and a numbered episode, reopening offline and then disconnecting. Do not share screenshots of credentials.
