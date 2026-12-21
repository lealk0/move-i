# Android design

The app module contains a single Compose activity. Shell owns the current top-level destination. Library owns the active detail, search text and settings route. Saveable state preserves selection on rotation. Narrow windows use bottom navigation. Wide windows use a rail.

LibraryModel exposes a read-only StateFlow. Changes to settings and the demo's favorite and watched flags are written to app-private preferences. Demo is an offline fixture. Its numeric IDs and drawable indices must stay in the demo namespace when real media is introduced. Catalog normalization folds case and diacritics. Text search includes both episode languages and checks all query words.

## Boundaries for local files

Keep logical titles distinct from physical SAF document URIs. A directory grant is read-only. Keep an unavailable flag on disconnect, preserve user choices, and never infer deletion from a failed scan. Use Room with explicit migrations for durable library data, leaving presentation options in preferences. Keep parsing and scoring independent of Android so that test fixtures can run on the JVM.

## Manual checks on Android

- Cold start without network access. Check the DEMO label and that no media permission is requested.
- Select Details, save Umbra, return, then inspect My list. Toggle it off and verify the empty state.
- Search for "ultima inmersion". Open Pelagia, choose season 2, mark episode 1 watched. Enable spoiler protection and compare the two cards.
- Rotate while in a detail view. Check system Back, D-pad focus and selection on both a phone and a handheld.
- Relaunch after changing language and poster size. Verify that preferences persist and no artwork requests go online.

Device testing is outstanding. Automated checks cover the JVM models and resource compilation, not physical controller or dual-screen behavior.

## Alpha 03

Storage opens Room schema 2 with an additive migration. The metadata table keys each JSON payload by root URI and document ID. MetadataModel serializes provider tasks on IO. Tmdb implements Provider with injectable JSON and image transports. TmdbNetwork limits response size, keeps authorization on the API host and saves completed artwork in the private files directory. Coil loads only local files and the attribution asset. TokenStore keeps AES-GCM ciphertext in private preferences and the key in Android Keystore.
