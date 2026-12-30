# Study notes: Tyndale Open Study Notes and classic commentaries

The record for the study notes in the reader and in About this book (#487), and for the classic
commentaries beside them in the study sheet (#503) and About this book (#595, [below](#classic-commentaries)): where they come
from, their license, what the app must show, and how the app gets them. Read it before changing the
notes, their credit, or how they're downloaded. In six other languages the notes are
[Aquifer's](#aquifer-notes-in-six-languages-613), with [Biblica's](#biblica-notes-in-the-gaps-614) where
those aren't finished, and in German there's [Rieger's commentary](#riegers-commentary-in-german-615). Bible text and its licenses are in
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
  with Retry; a damaged file is removed and offered again. `StudyEdition` holds the URL, size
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
4. Update `StudyEdition.ENGLISH`, the file name in `StudyNotesStore`, and this page. If the tables change, raise the script's `FORMAT` and the
   app's with it.

## Known limits

- English only. German (which also has [Rieger's commentary](#riegers-commentary-in-german-615)),
  Filipino and Korean show them in English, with a line saying so; six other
  languages have [Aquifer's notes](#aquifer-notes-in-six-languages-613).
- Next to the KJV, BSB or another version, the NLT phrases a note quotes won't always match the
  words above it.
- Notes use English verse numbering. Versions that number a few places differently (some Psalm
  titles, Malachi 4, Joel 2–3) can show the note for a neighbouring verse there.

## Aquifer notes in six languages (#613)

In Spanish, Portuguese, French, Indonesian, Simplified Chinese and Swahili, the study sheet and About
this book use Aquifer Open Study Notes: Mission Mutual's adaptation of Tyndale's notes, © 2026 Mission
Mutual, CC BY-SA 4.0 ([license and research](#aquifer-open-study-notes)). Checked 2026-12-29.

### How the app gets them

- **From Aquifer's own releases, never from a copy of ours.** When the reader taps Download, the app
  fetches that language's JSON zips from `https://github.com/BibleAquifer/<repository>/releases/download/<release>/<language>-json.zip`,
  checks each one's SHA-256, and turns them into the same SQLite tables as Tyndale's file on the
  phone (`AquiferDatabaseBuilder`, `AquiferNotes`), at `files/study_notes/aquifer-<language>-v1.sqlite`
  (`-v2` in Spanish and Swahili, which have Biblica's too).
  Nothing from Aquifer is in this repo or on its releases; unit tests use made-up notes.
- `StudyEdition` holds every URL, size and checksum. Releases: notes `v2026-12-17`, book
  introductions, summaries and themes `v2026-09-18`, profiles `v2026-10-23`.
- After that everything works offline. Offline or failed downloads say so, with Retry, as for Tyndale's.
- **Free:** GitHub Releases on a public repository need no key or account and have no bandwidth charge.
  If Aquifer ever removes a release, new downloads fail with the usual message; notes already on a
  phone keep working.

| Language | Download | Verse notes | Introductions | People (of 124) | Themes (of 299) |
| --- | --- | --- | --- | --- | --- |
| Spanish | 5.3 MB with Biblica's | 13,403: no 2 Chronicles–Esther, Ecclesiastes, Song of Songs or Jeremiah–Malachi, part of 1 Chronicles | 66 | 124 | none |
| Portuguese | 6.4 MB | 16,921 | 66 | 124 | 299 |
| French | 6.3 MB | 16,914 (8 more are empty and left out) | 66 | 124 | 138 |
| Indonesian | 5.5 MB | 16,923 | 66 | 124 | 9 |
| Chinese | 6.7 MB | 16,923 | 66 | 124 | 299 |
| Swahili | 3.3 MB with Biblica's | 5,063, in 16 books | 66 | 124 | 299 |

### Where a language has nothing

- In Spanish and Swahili, a chapter Aquifer doesn't reach shows [Biblica's](#biblica-notes-in-the-gaps-614),
  with a button to Tyndale's full notes on the same verses, labeled as English (#637).
- A chapter with no notes in the language at all shows Tyndale's English ones, with a line saying so. If the
  English notes aren't on the phone, the sheet says there are none yet and offers them.
- People and themes with no translation are listed in English too, once the English notes are on the
  phone. Aquifer's files don't say where an article belongs, so
  `app/src/main/assets/study/aquifer_articles.tsv` maps each to the same article in Tyndale's file:
  numbers only, built by `.github/scripts/build_study_article_table.py`.
- A reader who already had the English notes keeps seeing them, with a line offering their language's.

### What the app must do

- **Credit** under every page: "Aquifer Open Study Notes · © 2026 Mission Mutual · CC BY-SA 4.0 ·
  github.com/BibleAquifer · Adapted from Tyndale Open Study Notes © 2023 Tyndale House Publishers",
  and what the app changed (`StudyNotesCredit`). The tab and menu name the source: "Aquifer".
- **Changes:** the layout only. Aquifer's HTML becomes paragraphs, subheads, list items, bold,
  italics and links that open in the app; each note starts with its verses in bold, as Tyndale's do.
- **Chinese is converted from Traditional to Simplified** on the phone, with
  [OpenCC](https://github.com/BYVoid/OpenCC)'s character table (Apache 2.0, already in the app for
  search) and a short list of words (`ChineseSimplifier`). CC BY-SA allows changes when they're named,
  and the credit names this one. Compared with OpenCC's own `tw2s` on the whole text (2.2 million
  characters), only a few rare phrases differ. Wording stays as used in Taiwan.
- **Share alike:** the converted text stays under CC BY-SA 4.0. The app shows it and doesn't publish it.
- **Bible Helper:** the license allows it, but these notes don't go to Bible Helper or any AI feature,
  like Tyndale's.

### Known limits

- Aquifer marks all of these except most of the Indonesian as not reviewed by its editors, and
  doesn't say how they were translated. **No native reader has sampled them yet.**
- Links to Aquifer's Bible dictionary, and to a few English-only notes, show as plain text.
- Notes use English verse numbering, as Tyndale's do.

### Updating to a newer release

1. Check the repository's README still gives the same license.
2. Put the new release, sizes and SHA-256s (`gh release view -R BibleAquifer/<repository> --json assets`)
   in `StudyEdition`, raise the version in `StudyNotesStore.databaseName`, and update this page. If
   Spanish or Swahili is complete by then, its Biblica file can go.
3. If articles were added, run `build_study_article_table.py` again.

## Biblica notes in the gaps (#614)

Aquifer's Spanish notes miss 287 chapters and its Swahili ones 888. There the app shows Biblica Study
Notes, © 2023 Biblica Inc., translated by Mission Mutual, CC BY-SA 4.0
([license and research](#biblica-study-notes)). Checked 2026-12-29.

| Language | Chapters Aquifer misses | Filled by Biblica | Still English |
| --- | --- | --- | --- |
| Spanish | 287: 22 whole books and part of 1 Chronicles | 287, with 91 notes | none |
| Swahili | 888: 50 whole books | 756, with 426 notes | 132 Psalms |

- **Why only the gaps, and not a source of its own in the menu:** where Aquifer has notes, they're
  verse by verse and Biblica's one note for several chapters adds little, so a second source would be
  another tab and download for text most readers would skip. In a gap it's the only one in their
  language. For the same reason the four languages Aquifer covers whole don't get it.
- **One download.** `<language>-json.zip` from
  [BiblicaStudyNotes](https://github.com/BibleAquifer/BiblicaStudyNotes/releases/tag/v2026-11-02)
  v2026-11-02 comes with the language's Aquifer files, about 0.5 MB more, checked and converted the
  same way. Nothing from it is in this repo or on its releases.
- **Never mixed in a chapter:** only notes that reach a chapter Aquifer misses are kept, and where one
  also runs into a chapter Aquifer has, it's left out there (`StudyNoteMatching.oneSource`). Their
  numbers start at `StudyEdition.biblicaIdBase`, which is how the app knows whose a note is.
- **Credit** under them: "Biblica Study Notes · © 2023 Biblica Inc. · CC BY-SA 4.0 ·
  github.com/BibleAquifer · Translated by Mission Mutual. TreasuredWord only changed the layout.", and
  a line above says they're Biblica's and on whole passages. The tab still says "Aquifer", whose
  project publishes both.
- **Tyndale's too, in English (#637):** under that line, "Read Tyndale's full notes in English" opens
  them on top of Biblica's, titled "Tyndale (English)" with Tyndale's own credit. They're the English
  file above: if it isn't on the phone, that page offers its download, and it works offline afterwards.
- **Not used:** Biblica's book introductions, since Aquifer has all 66 in both languages. Its links
  to a list of key terms show as plain text.
- **Limits:** marked as not reviewed by Aquifer's editors, and no native reader has sampled them yet.
  They don't go to Bible Helper or any AI feature.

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
- **English only**, like Tyndale's notes, except [Rieger's](#riegers-commentary-in-german-615): in other
  app languages a line says so.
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

## Rieger's commentary in German (#615)

Carl Heinrich Rieger's devotional reflections, printed in Stuttgart in 1833 and 1835, public domain
([license and research](#rieger-german)). Catalog id `rieger`, "Carl Heinrich Riegers Kommentar".
Checked 2026-12-29 on its whole text: 740 notes in 324 chapters.

- **Offered only when the app is in German**, as the tab right after the study notes
  (`Commentary.forLocale`). The study notes stay the default, since Rieger covers under half of the
  books. If the app's language changes, the choice is put aside, and comes back with German.
- **28 books:** Psalms, Hosea to Malachi, John (chapter 3 only), Acts, Romans, 1 Corinthians,
  Galatians to Philemon and 1 Peter. Nahum 2 is missing too. Anywhere else the tab says there are no
  notes, lists what it covers, and has a button to the English study notes. The app knows the books
  (`Commentary.books`), so for the others it asks the site nothing and says so offline too.
- **Not in About this book:** it has no book introductions in the API (some stand inside a book's first
  note, and show there). With Rieger chosen in the study sheet, About this book shows the study notes'.
- **Credit:** "Carl Heinrich Riegers Kommentar · Public domain · via bible.helloao.org", with "Public
  domain" linked to CrossWire's module page, which the catalog gives as its license.
- **The words aren't changed.** The app decodes the HTML entities (`&uuml;` → ü, `HtmlEntities`), sets
  the old print's double hyphen as a hyphen ("Buß=Gebet" → "Buß-Gebet"), joins sentences the file breaks over two lines, and links references written
  the German way ("Römer 3,1-8", "1. Joh. 2:4", `GermanReferences`). "Kap. 4, 10" and "V.8" name no
  book and stay text. The old spelling ("GOtt", "HErr") stays.
- **Bible Helper:** public domain would allow it, but it doesn't go to Bible Helper or any AI feature,
  like the other notes.
- **Same delivery and privacy** as the other commentaries (the same
  host, a chapter at a time, kept for offline), so no new service or kind of data.
- **Known limits in the source:** some references follow Luther's verse numbering, which differs by a
  few verses from the app's in the Psalms and the minor prophets. The file puts its note on Hosea 14,10
  at Joel 1:1 and the one on Jonah 2,11 at Jonah 3:1; each note's first line says what it's really on.

## Other languages: sources found (#585)

Aquifer Open Study Notes ([above](#aquifer-notes-in-six-languages-613)), Biblica's
([above](#biblica-notes-in-the-gaps-614)) and Rieger's ([above](#riegers-commentary-in-german-615)) are now
in the app; the rest is research only. Checked 2026-12-28 on each source's own page, and
coverage counted from its files. Accepted means public domain, CC0, CC BY or CC BY-SA, with no fee
and no ads or AI condition. CC BY-SA and public domain don't bar AI use, but like today's notes none
of these go to Bible Helper without a new decision.

### Recommendation

1. **Aquifer Open Study Notes first** (#613): Spanish, Portuguese, French, Indonesian, Simplified
   Chinese and Swahili from one source. They're the Tyndale notes the app already shows, translated,
   so the study sheet, book introductions and download can mostly be reused.
2. **Biblica Study Notes second** (#614): the whole Bible in the same six languages. Shorter, but
   they fill the books Aquifer's Spanish and Swahili notes don't have yet.
3. **Rieger's commentary for German third** (#615): the only usable German source, and only 28
   books. Its API is already in the app.
4. **Filipino and Korean stay in English for now.** What exists is either written for Bible
   translators (Filipino) or has an open copyright question and old Catholic wording (Korean). The
   developer decides whether either is good enough, or whether to try translating Tyndale's notes.

### Per language

| Language | Source | License | Coverage | Accepted? |
| --- | --- | --- | --- | --- |
| Spanish | [Aquifer Open Study Notes](#aquifer-open-study-notes) | CC BY-SA 4.0 | 13,403 of 16,923 notes: all of the NT; OT Genesis–2 Kings, part of 1 Chronicles, Job, Psalms, Proverbs, Isaiah | **Yes, build first** |
| | [Biblica Study Notes](#biblica-study-notes) | CC BY-SA 4.0 | Whole Bible, 751 section notes | **Yes, second** (fills the OT gaps) |
| Portuguese | Aquifer Open Study Notes | CC BY-SA 4.0 | Whole Bible, 16,921 notes | **Yes, build first** |
| | Biblica Study Notes | CC BY-SA 4.0 | Whole Bible, 751 | Yes, second |
| French | Aquifer Open Study Notes | CC BY-SA 4.0 | Whole Bible, 16,922 notes (8 of them empty) | **Yes, build first** |
| | Biblica Study Notes | CC BY-SA 4.0 | Whole Bible, 751 | Yes, second |
| | Augustine, Chrysostom and Jerome (CrossWire `FreAug`, `FreChry`, `FreJer`) | Public domain, says each module | Not counted | License yes; not needed, Aquifer is complete |
| Indonesian | Aquifer Open Study Notes | CC BY-SA 4.0 | Whole Bible, 16,923 notes | **Yes, build first** |
| | Biblica Study Notes | CC BY-SA 4.0 | Whole Bible, 751 | Yes, second |
| Simplified Chinese | Aquifer Open Study Notes | CC BY-SA 4.0 | Whole Bible, 16,923 notes, but in **Traditional** characters | **Yes, build first**, converted to Simplified |
| | Biblica Study Notes | CC BY-SA 4.0 | Whole Bible, 751, also Traditional | Yes, second |
| Swahili | Aquifer Open Study Notes | CC BY-SA 4.0 | 5,063 notes, 16 books: Genesis, Exodus, Leviticus, Deuteronomy, Job, the Gospels, Titus, 1–2 Peter, 1–3 John, Jude | **Yes, build first** |
| | Biblica Study Notes | CC BY-SA 4.0 | Whole Bible, 750 | **Yes, second** (needed for the other 50 books) |
| | [Door43 translation notes](https://git.door43.org/Door43-Catalog/sw_tn) | CC BY-SA 4.0 | Has all 66 books; notes not counted | License yes; not needed (written for translators) |
| German | [Rieger](#rieger-german) | Public domain | 28 books, 740 notes: Psalms, the twelve minor prophets, Acts, Romans, 1 Corinthians, Galatians–Philemon, 1 Peter, one note on John | **Yes, third** |
| | [Matthias Ansorg](https://www.crosswire.org/sword/modules/ModInfo.jsp?modName=MAK) (`mak` on bible.helloao.org) | Public domain | 705 notes scattered over 44 books | License yes; not recommended: one person's dated study notes |
| | [Offene Bibel](https://offene-bibel.de/) | CC BY-SA 3.0 | About 30 commentary pages, mostly Mark | License yes; too little |
| Filipino | [Door43 translation notes](#filipino-door43-translation-notes) | CC BY-SA 4.0 | 66 books, 13,437 verse files | License yes; not recommended as it is |
| Korean | [1941 New Testament with notes](#korean-the-19411948-new-testament) | Marked public domain on Wikisource; US status unsettled | Epistles and Revelation; the Gospels and Acts are a separate, less clear book | **Not yet** |

### Aquifer Open Study Notes

- **What:** Mission Mutual's adaptation of Tyndale Open Study Notes, in ten languages. The English
  has 16,923 notes, the same number as Tyndale's file.
- **License:** the [README](https://github.com/BibleAquifer/AquiferOpenStudyNotes#license) and each
  language's `metadata.json`: "© 2026 Mission Mutual", CC BY-SA 4.0, "an adaptation of Tyndale Open
  Study Notes © 2023 Tyndale House Publishers". The credit must name both, link the license, and say
  what the app changed.
- **Format:** JSON, one file per book, with simple HTML. Each note has its start and end verse as
  codes (`43001001`) and as `JHN 1:1`; Bible references are tagged the same way. English verse
  numbering.
- **Also there,** each in its own repository under the same license: book introductions and their
  summaries (all six languages, 66 books), profiles of people (all six), and themes (not Spanish;
  partial in French and Indonesian).
- **How to get it free:** the source's
  [releases](https://github.com/BibleAquifer/AquiferOpenStudyNotes/releases) (v2026-12-17) have one
  JSON zip per language, 1.6–5.4 MB. Suggested: a script turns each into the same SQLite format as
  Tyndale's file, put on this repo's Releases, as today. GitHub Releases cost nothing, have no
  bandwidth charge and allow files up to 2 GB. The [Aquifer API](https://github.com/BibleAquifer/docs)
  needs a key and allows 1,000 requests a minute, so the app shouldn't depend on it.
- **Quality:** each note has a `review_level`. "Professional" means Aquifer's editors worked on it;
  "None" means it's as the provider supplied it. Indonesian has 11,502 Professional notes of 16,923;
  Spanish, Portuguese, French, Chinese and Swahili have none. Nothing found says how they were
  translated. **A native reader should sample each language before release.**
- **Chinese:** the README says Simplified, but the only files are `zht`, and the text is Traditional.
  [OpenCC](https://github.com/BYVoid/OpenCC) (free, Apache 2.0) can convert it in the script. That's
  a change to say in the credit, and it leaves some wording as used in Taiwan.
- **Still growing:** the notes were last updated 2026-12-17, so a later release may complete Spanish
  and Swahili.

### Biblica Study Notes

- **License:** [README](https://github.com/BibleAquifer/BiblicaStudyNotes#license): "© 2023 Biblica
  Inc.", CC BY-SA 4.0, translated by Mission Mutual under the same license.
- **Format and fetching:** as above; about 0.5 MB zipped per language (release v2026-11-02). The
  notes cover sections, not single verses: 751 for the whole Bible, 527 of them in the NT.
- **Book introductions** in a second repository: Spanish, Portuguese, French, Swahili and Chinese,
  not Indonesian.
- All notes are `review_level` "None", and the Chinese is Traditional here too.

### Rieger (German)

- **What:** Carl Heinrich Rieger's devotional reflections, from editions printed in 1833 and 1835.
- **License:** the [CrossWire module page](https://www.crosswire.org/sword/modules/ModInfo.jsp?modName=Rieger):
  "Public Domain -- copy freely".
- **How to get it free:** `https://bible.helloao.org/api/c/rieger/<BOOK>/<chapter>.json`, the API
  already used for Matthew Henry: no key, no published limit, nothing to host.
- **Limits:** nothing on most of the OT, the Gospels (but one note), 2 Corinthians, Hebrews, James,
  2 Peter, 1–3 John, Jude or Revelation. The German is old ("GOtt", "HErr"), and umlauts arrive as
  HTML entities (`&auml;`) that the app must decode.

### Filipino: Door43 translation notes

- [`Door43-Catalog/tl_tn`](https://git.door43.org/Door43-Catalog/tl_tn),
  [CC BY-SA 4.0](https://git.door43.org/Door43-Catalog/tl_tn/src/branch/master/LICENSE.md), Markdown,
  one file per verse, about 4 MB zipped.
- They're for people **translating** the Bible: short glosses, and advice such as "this can be
  translated with an active verb", with over 37,000 links to a translation manual. Some notes do
  explain the verse, but a reader would find most of it odd. No other open Filipino source was found.

### Korean: the 1941/1948 New Testament

- [Epistles and Revelation](https://ko.wikisource.org/wiki/신약성서_서간·묵시편), translated by Fr.
  Arnulf Schleicher (died 1952), printed 1941: a Bible text with introductions
  and notes after each passage, about 106,000 characters of notes in 22 books.
- [Gospels and Acts](https://ko.wikisource.org/wiki/신약성서_상편): about 114,000 characters of notes.
  Wikisource dates it 1948, but this printing carries a 1964 church approval and doesn't clearly say
  who wrote the notes or when.
- **Why not yet:** Wikisource marks both "PD-old-50" (author dead over 50 years). That doesn't settle
  the United States, where older foreign works can still be protected, or the 1964 printing. The text
  is also Catholic, in 1940s Korean, with book and person names today's readers may not know.
- No Korean study notes were found on Aquifer, Door43, CrossWire or bible.helloao.org.

### Not accepted

| Source | Languages | Why |
| --- | --- | --- |
| [Kingcomments](https://www.kingcomments.com/) | German, Portuguese and others | "All rights reserved"; its CrossWire modules allow only non-commercial use |
| *Chaque jour les Écritures* (CrossWire `FreCJE`) | French | Copyrighted; permission was given to CrossWire only |
| [Enduring Word](https://enduringword.com/permissions/) | Several | Needs permission to reuse |
| [Free Bible Commentary](https://www.freebiblecommentary.org/) (Bob Utley) | Several | Its own terms (free copies only, with credit), not an open license. Seen in search results; the page itself wouldn't load |
| `wilochoa/comentarios-biblicos` (a lead in #585) | Spanish | The GitHub repository no longer exists |
| Matthew Henry in Spanish, Korean and so on | | The original is public domain, but no openly licensed translation was found; those on sale are modern works |
| unfoldingWord translation notes, Fia guides (Aquifer, Door43) | Several | License fine (CC BY-SA 4.0), but written for Bible translators |

[bible.helloao.org](https://bible.helloao.org/api/available_commentaries.json) has no commentary in any
of the nine languages except the two German ones above.
