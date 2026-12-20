# Local filename recognition

RecognitionBenchmark builds 500 fictional two-part names from a fixed 25 × 20 vocabulary and applies 20 naming conventions. Every path is unique. Expected fields are given separately from the parser. An exact match requires the same title, release year, season, ordered episode list and edition. To export the matrix, set MOVEI_MATRIX to an absolute writable TSV filename before running the test.

| Family | Baseline c74dd11 | Revised |
| --- | ---: | ---: |
| Movies | 1500/2000 | 2000/2000 |
| Editions | 500/1000 | 1000/1000 |
| Series | 2500/3000 | 3000/3000 |
| Multiple episodes | 500/500 | 500/500 |
| Season folders | 500/1000 | 1000/1000 |
| Absolute numbering | 500/1000 | 1000/1000 |
| Specials | 500/500 | 500/500 |
| Release tags | 0/1000 | 1000/1000 |
| Total | 6500/10000 | 10000/10000 |

This is a regression suite tuned against the patterns above. It cannot predict accuracy on a real library. It does not open videos, identify actors or match external IDs. Misspelled titles, ambiguous trailing years, ranges and nonstandard numbering require review. Only an explicit episode pattern or a numbered file inside a season folder should be used to infer an episode. A local hint must never overwrite confirmed metadata.
