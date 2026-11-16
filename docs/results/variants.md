Configuration of the tutorial (DEFAULT) against one variant per engine, measured in the same run with
`jbang benchmark --engines <engine> --variants DEFAULT,<VARIANT> --lines 100,5000 --runs 1`
(chromium with `--runs 3`: the median of three runs).

| Engine | 100 lines (ms) | 5000 lines (ms) | Memory per document, 100 lines (MB) | Cold start (ms) |
|---|---:|---:|---:|---:|
| pdfbox (DEFAULT) | 45.2 | 353 | 31.3 | 661 |
| pdfbox (GSUB) | 201 | 5,143 | 244 | 1,080 |
| openpdf (DEFAULT) | 114 | 391 | 83.8 | 500 |
| openpdf (FULL_COMPRESSION) | 164 | 385 | 83.8 | 436 |
| itext (DEFAULT) | 123 | 23,566 | 76.8 | 1,001 |
| itext (UNTAGGED) | 59.8 | 1,918 | 52.4 | 653 |
| openhtmltopdf (DEFAULT) | 138 | 3,008 | 67.9 | 2,175 |
| openhtmltopdf (PDFA_2B) | 92.2 | 1,254 | 51.5 | 1,688 |
| flying-saucer (DEFAULT) | 193 | 3,106 | 114 | 2,054 |
| flying-saucer (FAST_COMPRESSION) | 175 | 1,595 | 112 | 2,323 |
| chromium (DEFAULT) | 1,195 | 15,065 | 125 | 6,437 |
| chromium (LIGHT_FIRST_PASS) | 1,201 | 12,701 | 117 | 6,652 |
| jasperreports (DEFAULT) | 285 | 1,023 | 89.2 | 6,675 |
| jasperreports (PRECOMPILED) | 232 | 1,010 | 88.8 | 1,950 |
| fop (DEFAULT) | 261 | 4,424 | 109 | 3,728 |
| fop (NO_COMPLEX_SCRIPTS) | 218 | 3,774 | 91.3 | 3,356 |

Chromium, every run (ms): DEFAULT 1,242 / 1,195 / 1,121 with 100 lines and 15,065 / 15,397 / 14,984 with 5,000;
LIGHT_FIRST_PASS 1,234 / 1,201 / 1,123 and 12,701 / 22,480 / 12,249.
