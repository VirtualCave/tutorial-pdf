Configuration of the tutorial (DEFAULT) against one variant per engine, measured in the same run with
`jbang benchmark --engines <engine> --variants DEFAULT,<VARIANT> --lines 100,5000 --runs 1 --skip-build`
(chromium with `--runs 3`: the median of three runs), on Java 27.

| Engine | 100 lines (ms) | 5000 lines (ms) | Memory per document, 100 lines (MB) | Cold start (ms) |
|---|---:|---:|---:|---:|
| pdfbox (DEFAULT) | 51.2 | 390 | 26.0 | 728 |
| pdfbox (GSUB) | 196 | 5,008 | 219 | 1,012 |
| openpdf (DEFAULT) | 356 | 629 | 199 | 726 |
| openpdf (FULL_COMPRESSION) | 335 | 559 | 199 | 639 |
| itext (DEFAULT) | 104 | 18,840 | 74.8 | 915 |
| itext (UNTAGGED) | 57.3 | 1,646 | 51.4 | 761 |
| openhtmltopdf (DEFAULT) | 167 | 3,034 | 81.9 | 2,000 |
| openhtmltopdf (PDFA_2B) | 115 | 1,318 | 66.7 | 1,895 |
| flying-saucer (DEFAULT) | 522 | 2,807 | 241 | 2,123 |
| flying-saucer (FAST_COMPRESSION) | 513 | 1,541 | 241 | 1,915 |
| chromium (DEFAULT) | 1,016 | 9,687 | 124 | 4,741 |
| chromium (LIGHT_FIRST_PASS) | 918 | 8,530 | 115 | 4,441 |
| jasperreports (DEFAULT) | 568 | 1,005 | 207 | 4,120 |
| jasperreports (PRECOMPILED) | 566 | 1,035 | 207 | 1,571 |
| fop (DEFAULT) | 195 | 3,183 | 118 | 2,158 |
| fop (NO_COMPLEX_SCRIPTS) | 157 | 2,292 | 101 | 2,004 |

Chromium, every run (ms): DEFAULT 1,020 / 1,002 / 1,016 with 100 lines and 9,648 / 9,687 / 10,257 with 5,000;
LIGHT_FIRST_PASS 869 / 918 / 1,011 and 8,876 / 8,530 / 8,406.
