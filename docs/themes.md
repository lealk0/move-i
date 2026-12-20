# Move-i Classic · theme API 1

CinemaTheme stores the palette, Material typography, spacing, poster width and ratio, corner radius and transition duration. MoveTheme installs those defaults. Themes.resolve falls back to Move-i Classic for unknown names. New internal styles belong in the registry, independent of storage and playback.

Proposed .movetheme format (not imported in this build): ZIP with manifest.json, colors.json, typography.json, layout.json, animations.json and optional preview.webp, fonts/, icons/ and backgrounds/.

```json
{"name":"Midnight","author":"Creator","version":"1.0.0","themeApiVersion":1,"minimumAppVersion":"1.0.0","accentColor":"#8B5CF6","preview":"preview.webp"}
```

A future importer must allow only known declarative fields and validated assets. Reject executable content, absolute paths, traversal, symlinks, duplicate paths and unsupported versions. Limit file count, expanded bytes, image dimensions and font sizes before activation. Stage validation separately and revert to Classic on failure.
