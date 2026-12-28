# Study notes: Tyndale Open Study Notes and classic commentaries

The record for the study notes in the reader and in About this book (#487), and for the classic
commentaries beside them in the study sheet (#503) and About this book (#595, [below](#classic-commentaries)): where they come
from, their license, what the app must show, and how the app gets them. Read it before changing the
notes, their credit, or how they're downloaded. Bible text and its licenses are in
[bible-licensing.md](bible-licensing.md).

Last checked: 2026-12-23 (the commentaries' book introductions: 2026-12-28).

## Source

- **What:** Tyndale Open Study Notes, a study Bible's notes from Tyndale House Publishers: 16,923
  verse notes, 66 book introductions and their short summaries, 124 profiles of Bible people and
  299 theme articles. English only, written for the NLT, with English verse numbering.
- **Where:** https://tyndaleopenresources.com/ → `tyndale_open-studynotes.zip`, release 1.25
  (files dated 2022-11-02). Downloaded 2026-12-23; SHA-256 of the zip
  `7b4d5ae088449d5a6925170c4b89b978acee2f78f73dc6b8a278fa948a7e8498`.
- **Not** GotQuestions.org or BibleProject content (those stay link-only), and not licensed
  Scripture, so the YouVersion rules don't apply. The notes quote short NLT phrases; those phrases
  are part of the open-licensed notes.

## License

The zip's `_README.txt`, checked 2026-12-23:

> Tyndale Open Study Notes. Copyright (C) 2022 by Tyndale House Publishers.
> This work is licensed under the Creative Commons Attribution-ShareAlike 4.0 International
> License.

It also says that copies of the unmodified work must clearly credit Tyndale's copyright, and that a
modified or translated version must say what changed and be credited as: "Adapted from Tyndale Open
Study Notes. The original work by Tyndale House Publishers is available for free at
http://www.tyndaleopenresources.com." A modified version must stay under CC BY-SA.

Nothing in the license costs money, limits a free app, or reaches the app's own code.

### What the app must do

- **Credit** on every screen that shows the notes (the study sheet and About this book): "Tyndale
  Open Study Notes · © 2022 Tyndale House Publishers · CC BY-SA 4.0 · tyndaleopenresources.com",
  with the license and the site linked (`StudyNotesCredit` in `components/StudyNotesSheet.kt`).
- **Don't change the text** without saying so. The app's file only changes the format: XML to
  SQLite, the markup reduced to paragraphs, subheads, list items, bold, italics and links, small
  caps set as capitals, and links rewritten to open inside the app. That's not a change to the
  text. If the text is ever edited or translated, use the "Adapted from…" credit above, list the
  changes here and in the release notes, and keep that version under CC BY-SA.
- **Share alike:** the file on the release is under CC BY-SA 4.0 too, and its release notes say so.
- The notes don't go to Bible Helper or any AI feature (not part of #487; a new decision if wanted).

## How the app gets them

- `.github/scripts/build_study_notes.py` turns the official zip into one gzipped SQLite file. It's
  run by hand; the output is **not committed**, so the repo holds no Tyndale text (unit tests use
  made-up notes only).
- The file is an asset on this repo's GitHub Release
  [`study-notes-v1`](https://github.com/Daniel-Pino-2000/TreasuredWord/releases/tag/study-notes-v1):
  `study-notes-v1.sqlite.gz`, 3,092,552 bytes (about 10 MB unpacked), SHA-256
  `105ffd785c3a06a6d6d591fc9330a4245829778c82e01b7caef8a895d45431fb`.
- The app downloads it once, when the reader taps Download in the study sheet or About this book,
  checks the SHA-256 and the file's format, and keeps it in its own storage
  (`files/study_notes/`). After that everything works offline. Offline or failed downloads say so,
  with Retry; a damaged file is removed and offered again. `StudyNotesStore` holds the URL, size
  and checksum.
- **Free:** GitHub Releases on a public repo cost nothing, allow files up to 2 GB, and have no
  bandwidth charge. If GitHub were unreachable, the download fails with the usual message and the
  rest of the app is unaffected.
- **Privacy:** the request goes to github.com and its release servers, which see the phone's IP
  address. Nothing about the reader is sent. `docs/privacy-policy.md` names it.

## Publishing a new file

1. Download the zip from tyndaleopenresources.com and check `_README.txt` still says the same.
2. `python .github/scripts/build_study_notes.py tyndale_open-studynotes.zip out/study-notes-v2.sqlite.gz`
3. Make a new release (`study-notes-v2`), never replace an old file: phones check the SHA-256, and
   an old app version keeps downloading the file it knows. Put the credit and license in the
   release notes, as in `study-notes-v1`.
4. Update `DOWNLOAD_URL`, `DOWNLOAD_SHA256`, `DOWNLOAD_BYTES` and the file name in
   `StudyNotesStore`, and this page. If the tables change, raise the script's `FORMAT` and the
   app's with it.

## Known limits

- English only. In other app languages the notes show in English, with a line saying so.
- Next to the KJV, BSB or another version, the NLT phrases a note quotes won't always match the
  words above it.
- Notes use English verse numbering. Versions that number a few places differently (some Psalm
  titles, Malachi 4, Joel 2–3) can show the note for a neighbouring verse there.

## Classic commentaries

The study sheet's tabs after "Study notes (Tyndale)" (#503), and the other choices in the source menu
of About this book's Study section (#595). It's one choice, shared by both and remembered
(`StudySourceStore`); Tyndale is the default. Last checked: 2026-12-23, book introductions 2026-12-28.

### Source and license

From [bible.helloao.org](https://bible.helloao.org), the free API the app already uses for Bibles and
audio: no key, no account, no published limit. Its catalog,
`GET https://bible.helloao.org/api/available_commentaries.json`, checked 2026-12-23:

| Tab | Id | Catalog name | License in the catalog | Books |
| --- | --- | --- | --- | --- |
| Matthew Henry | `matthew-henry` | Matthew Henry Bible Commentary | Public Domain Mark 1.0 (`licenseUrl` https://creativecommons.org/publicdomain/mark/1.0/, no notes or notice) | 65: no Song of Songs |
| Jamieson-Fausset-Brown | `jamieson-fausset-brown` | Jamieson-Fausset-Brown Bible Commentary | Public Domain Mark 1.0 (same) | 66 |

Both are old (Matthew Henry's from the early 1700s; Jamieson, Fausset and Brown's from
1871), so they're in the public domain everywhere. Public Domain Mark has no conditions; the app
credits them anyway. They aren't licensed Scripture, so the YouVersion rules don't apply, and they
show with any version.

Other commentaries in the catalog that could be added later: `john-gill`, `keil-delitzsch` and
`john-calvin` are also marked Public Domain Mark 1.0 there. The rest (Adam Clarke, Barnes,
Scofield 1917, TSK…) point to CrossWire SWORD module pages for their license: check each module page
and record it here before adding one.

### What the app shows

- **Credit** under every commentary page: "<catalog name> · Public domain · via bible.helloao.org",
  with "Public domain" linked to the Public Domain Mark and the site linked to bible.helloao.org,
  through `ExternalLinks` (`CommentaryCredit` in `components/CommentaryViews.kt`).
- **English only**, like Tyndale's notes: in other app languages a line says so.
- **The text isn't changed.** It's plain text in the API; the app only lays it out: a paragraph
  per line, a line in capitals as a heading, the words a Jamieson-Fausset-Brown note is on in bold
  with its "--" shown as a dash, and Bible references (e-Sword style, "Joh 3:16", "Co1 13:4") as
  links that open the reader. Everything else is escaped text, never HTML
  (`CommentaryText` in `data/model/Commentaries.kt`).
- **The selected verses first:** the API gives one note per starting verse, and a note runs to the
  next one (Matthew Henry writes on sections such as John 3:1–21; Jamieson-Fausset-Brown mostly
  verse by verse). The sheet shows the notes covering the selection, and "Read the whole chapter's
  notes" opens the rest. Jamieson-Fausset-Brown's note on verse 1 comes in the chapter's
  `introduction` field, so the sheet shows it for verse 1.
- They don't go to Bible Helper or any AI feature.

### Book introductions (About this book, #595)

`GET https://bible.helloao.org/api/c/<id>/books.json` gives each book an `introduction`. Checked
2026-12-28:

| Commentary | Books with an introduction | File |
| --- | --- | --- |
| Matthew Henry | 65: all but the Song of Songs | 274 KB |
| Jamieson-Fausset-Brown | all 66 | 531 KB |

- About this book shows the first lines, then "Read the full introduction", with the same credit
  under it. For a book without one it says so.
- **Left out, since it isn't the commentary's text:** the line "Next: Genesis Chapter 1" that ends
  every Jamieson-Fausset-Brown introduction (left from a website), and Matthew Henry's introduction
  to Numbers being there twice (`CommentaryJson.parseBookIntroductions`). Matthew Henry's title line
  ("An Exposition, with Practical Observations, of…") is a heading, not shown while collapsed.
- People and themes always come from Tyndale's notes; the commentaries have none.

### Known limits

- bible.helloao.org keeps at most about 32,700 characters per note, so Matthew Henry's longest
  sections (John 3:1–21 and 3:22–36, Matthew 5:3–12, Philemon 8–21…) stop mid-word there: 4 of 82
  sections sampled on 2026-12-23. The app adds "…" to such a note (`CommentaryJson.markCutShort`)
  rather than pretend it's whole. The full text is in CrossWire's SWORD module if that ever matters.
- Notes use the KJV's verse numbering.

### How the app gets them

- One chapter at a time, `GET https://bible.helloao.org/api/c/<id>/<BOOK>/<chapter>.json` (USFM
  book code), the first time it's opened; a chapter is 5–220 KB. Nothing is downloaded in bulk.
- The answer is kept as it came in `files/commentaries/<id>/<BOOK>/<chapter>.json` and read from
  there afterwards, offline too. A 404 (a book the commentary skips) is remembered as
  `<chapter>.missing`, so offline it still says the commentary has nothing there. Not in the
  phone's backup (`data_extraction_rules.xml` lists only what's backed up).
- The book introductions come all in one file per commentary, the first time one is opened, kept as
  `files/commentaries/<id>/books.json`; after that every book's opens offline.
- Offline before a chapter or the introductions are kept, or if the site doesn't answer, the sheet says the commentary
  couldn't load, with Retry; the reader and Tyndale's notes are unaffected.
- **Free:** bible.helloao.org has no key, no account and no published limit or charge.
- **Privacy:** the requests go to bible.helloao.org, which sees the phone's IP address and which
  commentary and chapter it asked for; nothing else about the reader is sent.
  `docs/privacy-policy.md` names it.
