# Study notes: Tyndale Open Study Notes

The record for the study notes in the reader and in About this book (#487): where they come from,
their license, what the app must show, and how the file the app downloads is built. Read it before
changing the notes, their credit, or how they're downloaded. Bible text and its licenses are in
[bible-licensing.md](bible-licensing.md).

Last checked: 2026-12-23.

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
