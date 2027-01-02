# Bible licensing: what TreasuredWord offers, why, and what it owes

This is the record of every decision about where TreasuredWord's Bible text comes from, the
licenses behind it, and the duties those licenses bring. **Read it before adding, removing or
changing a Bible version, adding AI or sharing features that touch Bible text, or adding anything
that costs money (donations, ads, purchases).** Issue #366 has the history.

Last reviewed: 2026-12-23 (ESV: application approved after the AI answer was corrected, #377;
Crossway's chapter audio added, #422). Before that: 2026-12-23 (ESV: application declined
2026-12-22; key moved to the server, no text-to-speech, #377); 2026-12-23 (Wordproject's Luther 1912 recording added, #537);
2026-12-05 (license requested from American Bible Society for RVR1960, CEV and GNT, #376);
2026-11-27 (ESV added, #377; other-language licenses checked, #379).

## Where the text comes from

| Source | Versions | License | Offline |
|---|---|---|---|
| Bundled in the app | KJV | Public domain | Always |
| [bible.helloao.org](https://bible.helloao.org) | 1,500+ public-domain and openly licensed translations (RV1909, BSB, WEB…) | Each translation's own, shown in the reader's credit (#98) | Downloaded whole |
| [YouVersion Platform](https://developers.youversion.com) | **LBLA, NBLA, NASB 2020, NASB 1995, AMP** (Lockman) | Lockman Fast-track license, accepted 2026-11-21 | Each chapter is fetched the first time it's opened, then kept on the phone |
| [ESV API](https://api.esv.org) (Crossway), through our server | **ESV**, with Crossway's chapter audio (key approved 2026-12-23) | The API's non-commercial conditions, accepted by the developer when creating the API application (#377) | Each chapter is fetched when it's opened; at most 500 verses stay on the phone, never more than half of a book |

**Search by meaning's topical index** (#394) isn't Bible text: it's which verses Nave's Topical
Bible lists for each topic, used only on the server to rank search results (the app never shows it,
and only references leave the server). It comes from `NavesTopicalDictionary.csv` in
[BibleData](https://github.com/BradyStephenson/bible-data) by Brady Stephenson, licensed
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), made from Orville J. Nave's public-domain
*Nave's Topical Bible* (1896). The server keeps its entry labels and references, with whole
chapters expanded to their verses. It isn't copied into this repo.

The list of YouVersion versions is `app/src/main/java/com/application/bibleapp/data/model/YouVersionBibles.kt`.
A version may be added there only after its publisher's license is accepted in the portal and
recorded below. A YouVersion version taken off that list is deleted from phones at startup
(`YouVersionBibles.isWithdrawn`, #381), so removing one there is all an update needs to do.

## The YouVersion Platform account

- **Registered:** 2026-11-21, by the developer as an **Individual** ("Daniel Pino",
  profit designation Non Profit) at [platform.youversion.com](https://platform.youversion.com).
  The name and postal address given there are shared with each publisher whose Bible is used, to
  check eligibility.
- **App:** "TreasuredWord", **Non-commercial**, status **Live** since 2026-11-21, website = the privacy
  policy, Google Play URL set. Three confirmations were ticked: truly non-commercial and free with
  nothing behind a paywall; no advertisements; used to help people engage with the Bible in a way
  consistent with YouVersion's [Core Beliefs](https://platform.youversion.com/core-beliefs) (the
  Apostles' and Nicene Creed basics).
- **Made Live** on 2026-11-21, by the developer (#374). The portal says going live raises the API
  rate limits to "production based limits"; it asked only for the app's name and where it can be
  found, and started no review. The app name there is used in YouVersion's reporting.
- **The App Key** is a secret under the Platform terms ("keep confidential and not share with any
  third-party"):
  - local builds: `YOUVERSION_APP_KEY` in the git-ignored `local.properties`;
  - CI: the `YOUVERSION_APP_KEY` repository secret (App CI passes it to Gradle);
  - it reaches the app through `BuildConfig.YOUVERSION_APP_KEY`. A key inside an APK can be
    extracted; YouVersion's own Kotlin SDK puts it in client code the same way, and recommends no
    server proxy. If it leaks or is abused, create a new key in the portal, update both places,
    and release an update.
  - Without a key, the build still works and simply doesn't offer these versions.
- **Rate limit:** per key, not published (raised once the app went Live). On HTTP 429 the reader shows a calm "try again in a
  minute" message (`ChapterUnavailableMessage`). Whole Bibles are never fetched at once (1,189
  calls per reader could lock out every reader). A chapter is fetched when opened, and while a
  licensed version is read online the app reads ahead slowly in the background (#384,
  `LicensedReadAheadWorker`): the rest of the book, then the next books, one chapter about every
  15 s, on Wi-Fi or another unmetered network only, at most 100 chapters per phone per day. A 429
  (to the reader or the read-ahead) stops it until `Retry-After` has passed (5 minutes if it
  doesn't say) and doubles its pause, up to 4 minutes, back to 15 s the next day. Removing the
  version cancels it. The numbers live in `ReadAheadLimits` (`data/repository/LicensedReadAhead.kt`);
  raise them only if 429s turn out to be rare. A one-tap "download whole version" would come
  after that, if ever. The license allows it: Lockman's text may reach the phone "by live data
  connection or download to the user's device".

### YouVersion Platform Terms of Use (last modified 2026-08-17), accepted 2026-11-21

What we agreed to, and how the app keeps to it:

| Term | What it means for TreasuredWord |
|---|---|
| Free license to use the tools, revocable; either side can end it with 30 days' notice; YouVersion can suspend at once | If it ends, remove the YouVersion versions in an update and delete saved chapters |
| Keep the key confidential | See above |
| Keep any usage reporting built into the tools enabled | We call the REST API directly, so there's no SDK reporting to switch on. If we ever adopt the SDK, leave its reporting on |
| No use of YouVersion's names or logos ("YouVersion", "Bible App", "Life.Church"), and nothing implying partnership | The app's screens never name YouVersion; the credit names the publisher. The privacy policy names YouVersion only as where data goes, which the law requires |
| No reverse engineering, no competing service built from their tools | — |
| **AI: the tools may not be used with AI for open-ended chat, except to retrieve and display Scripture word for word, unaltered; no AI training** | Licensed text is **shown, never sent** (#383, rechecked 2026-11-21). Bible Helper's verse cards, search by meaning's results and Key passages show the reader's licensed version word for word (`loadAiVersePassage`, `resolveMeaningVerses`), fetching an unsaved chapter like the reader; offline or on a 429 a card falls back to the KJV whole, and a results list to the KJV whole. "Ask about this verse" sends the AI only the reference and the version's name (`AiQuestionPassage.dto`); the server quotes the public-domain BSB to the model instead (the KJV for the 16 verses the BSB leaves out, #496). Licensed text never reaches the server, its logs, evaluations or any AI training. Sending it to the AI would need YouVersion's written approval, which we're not asking for |
| Install security updates YouVersion flags | Watch YouVersion's notices (portal **Notifications**, the developer's email) |
| If the app ever charges money, tell users the YouVersion Bible App is free | Not applicable: the app is free and must stay so while these versions are offered |
| Oklahoma law, no class actions, we indemnify YouVersion | — |

## Crossway's ESV API (#377)

The ESV isn't on the YouVersion Platform. Crossway offers it free for non-commercial use through
its own [ESV API](https://api.esv.org). The developer creates the API application and accepts its
conditions on api.esv.org; Claude never does. The conditions are the list on api.esv.org's home page
and the "ESV Digital Permissions" section of [crossway.org/permissions](https://www.crossway.org/permissions/),
both read on 2026-11-27 and again on 2026-12-22 and 2026-12-23. The esv.org [Terms of Service](https://www.esv.org/about/terms/) apply too.

- **Application:** "TreasuredWord", submitted by the developer on 2026-11-27 as **Application
  development**, not a company, within the API v3 guidelines. Asked whether the API is used "in a
  platform that also uses AI", the answer was **Yes**, explaining that ESV text is never sent to,
  accessed or processed by any AI system (the no-AI rule below). Status: **pending staff approval**
  (the form says up to 3–4 weeks). Until a key exists the app doesn't offer the ESV (#377 stays open
  for the check with the real key). The form's own guidelines say "500 consecutive verses"; the app
  keeps to the stricter 500 verses in all.
- **Declined on 2026-12-22.** The account page says only that "all API applications must adhere to
  our API Guidelines", with no reason. Rereading both pages that day found one new rule: the no-AI
  rule now also bars "powering text-to-speech (TTS) or other synthetic audio generation
  technologies" (crossway.org/permissions). Where the app didn't meet the guidelines, or looked like
  it didn't: Memorize's Listen would have read ESV verses with text-to-speech; the key shipped
  inside every APK, where anyone can extract it ("You may not sell, share, or publish your access
  key"); the "also uses AI" Yes didn't show how the ESV is kept from the AI; and "Application
  development" didn't say what the app does with the text. **Changes (#377, 2026-12-23):** Listen
  is hidden for ESV verses, saying why; the key moved to our server, which fetches each chapter
  for the app; and a new application text that answers each condition point by point is on #377,
  for the developer to submit on api.esv.org (editing this application or making a new one).
  If it's declined again, the plan is to offer the ESV only as a link that opens the chapter on
  esv.org (`ExternalLinks`, no key needed).
- **Approved on 2026-12-23.** The developer had Claude edit the existing application on
  api.esv.org (in the built-in browser, with the developer signed in) and save it; the page then
  showed "Approved: Yes" and a key. The form's AI question doesn't ask about the platform: it asks
  whether "you intend for the ESV text to be used, accessed, or processed by any artificial
  intelligence (AI) system". The old answer was **Yes**, almost certainly why it was declined; the
  true answer is **No**, and that is what it says now. The other answers now match the server
  design above (key on the server, global limits, nothing stored there, no AI and no
  text-to-speech for the ESV) and give the Play listing as the website. The statement of faith has
  no field of its own: the "Yes" to "Does your use fall within the API3 guidelines?" covers it.
  The key went into Render's `ESV_API_KEY` by the developer's hand; it is recorded nowhere else.

- **The key** is a secret ("You may not sell, share, or publish your access key") and lives **only on
  our server**, as Render's `ESV_API_KEY` environment variable (since 2026-12-23; before that it
  was to ship in the APK as `BuildConfig.ESV_API_KEY`, which is publishing it). The app asks our
  server for a chapter (`GET /api/v1/esv/chapters/{bookId}/{chapter}`) or a page of word search
  (`POST /api/v1/esv/search`), and the server asks Crossway with the key. API.esv.org itself says
  the service "requires that you have access to a programming language on your web server".
  Setting the variable waits for an approved key and the developer's go-ahead. Without it
  `GET /api/v1/esv/status` says `available: false`, the app doesn't offer the ESV, and nothing
  changes for anyone. If the key leaks or is abused, create a new one on api.esv.org and replace
  the variable: no app update needed.
- **Free plan limits:** 5,000 queries a day, 1,000 an hour, 60 a minute, for the one key, so for all
  readers together; at most 500 verses or half a book per query. The server holds them itself
  (`EsvQuota`): it counts every query to Crossway per minute in Postgres (`esv_usage`, counts only,
  kept a day, so a Render restart doesn't reset them) and stops at each limit, answering
  `ESV_BUSY` (HTTP 429) instead of asking Crossway. Each IP also gets at most 20 a minute and 200
  an hour, so one phone can't use up everyone's share. Over a limit the reader shows its "try
  again in a minute" message, and search falls back to the saved chapters. There's no read-ahead
  for the ESV. A search asks for pages of 100, Crossway's longest (#636), one after another while
  Search is on screen, up to the 500 verses one page may show (#645): one query for a word in up to
  100 verses, three for "wicked", five at most (words in over 400 verses, like "love"). So a minute
  has room for 12 searches of the commonest words by everyone together (4 from one IP), an hour for
  200 and a day for 1,000; past a limit the list keeps what it has and offers Retry. Crossway finds whole words
  only, so longer ones ("wickedness" for "wicked") come from the saved chapters, with no query and
  within the same 500, and the screen says some may be missing (#707). Render's free
  plan handles this: a chapter is one small request, and nothing is charged at any limit.
- **Audio (#422):** the API's `GET /v3/passage/audio/?q=…` answers with a redirect to an MP3 of
  Crossway's own recording, read by a person. The server reads that redirect without following
  it (`EsvApiClient.chapterAudioUrl`) and gives the app only the address
  (`GET /api/v1/esv/audio/{bookId}/{chapter}`), which keeps it about ten minutes
  (`EsvAudioLinks`) so a pause or a seek doesn't cost another query; the app keeps it as long
  (`audio/EsvAudioResolver.kt`). The phone streams the MP3 from Crossway and saves none of it, so
  the 500-verse storage limit isn't touched. Each chapter listened to is one of the key's queries,
  under the same limits; past them the player says it couldn't play. Crossway's "ESV Audio
  Permissions" say the notice "must fully be listed on audio products quoting from the ESV" and
  that "verbal credit must also be given to the 'ESV'": the player shows the full notice with
  "ESV" linked to esv.org under every ESV chapter, and the recording is Crossway's own. These
  recordings are not text-to-speech, which Crossway bars for the ESV text.

| Condition | How the app meets it |
|---|---|
| **Non-commercial**: no charge for any part; Crossway counts donations, ads and sponsorships as commercial | The app's rule; see Donations below |
| For individuals and non-commercial organizations, consistent with the statement of faith on api.esv.org | The developer, as an individual, for a free app; the same Core Beliefs basics the app confirmed to YouVersion |
| Mobile apps allowed "without formal permission" when the general conditions are met; the "license to organizations, not to individuals" policy is for formal licenses beyond them | Nothing beyond the standard conditions is used |
| **Store at most 500 verses, or half of any book, whichever is less** | The server keeps no ESV text at all: each chapter goes straight back to the app, and the ESV routes are left out of the request log (`Monitoring.kt`). On the phone, `EsvStorage`: after each saved chapter the oldest go until at most 500 verses remain and no book has more than half its verses saved. A chapter that's more than half its book (Jude and the other one-chapter books, Haggai 2) is shown but never saved, only held in memory while the app runs (`unsavedEsvChapters`). Crossway "encourages" clearing the cache periodically; dropping the oldest does that |
| Display at most 500 verses, or half a book, on one page | A chapter at a time (Psalm 119 is 176 verses); search lists at most 500 verses (`EsvWordSearch.MAX_RESULTS`, #645), from the whole Bible in Bible order: a word common enough to be in half of a book fills the 500 across many books, or stops early in a long one |
| Don't change the words; headings, footnotes and verse numbers may be left out | `EsvHtmlParser` only drops the markup and the printed numbers. Footnotes and headings are kept |
| **The ESV copyright notice and "ESV" with the text; a link to www.esv.org on each page that uses it** | The chapter credit shows Crossway's current notice word for word (`EsvBible.NOTICE`, from crossway.org/permissions) with an esv.org link; word-search results end with the "ESV" tag linked to esv.org and the notice; Copy and Share add "(ESV)" and `https://www.esv.org` |
| Not translated in whole or in part into any other language | Nothing translates Bible text |
| **"The ESV text may not be used, accessed, or processed by any artificial intelligence (AI) system"**, including "producing AI-generated responses based on the ESV text", with no exception (crossway.org/permissions) | Stricter than Lockman's: the ESV is a **no-AI version** (`LicensedBibles.allowsAi` is false). Bible Helper's verse cards, Key passages and search by meaning show the KJV for ESV readers, saying so (`ai_version_kjv_note`), and never load an ESV chapter. "Ask about this verse" in the ESV sends only the reference and "ESV", and the conversation keeps no ESV text; the server quotes the BSB to the model, as for the other licensed versions. On the server the ESV routes keep nothing, and the Bible Helper's and search by meaning's code can't reach them (`EsvRoutesTest.theAiCodeCannotReachTheEsv` fails if that code ever names the ESV) |
| **Not for "powering text-to-speech (TTS) or other synthetic audio generation technologies"** (crossway.org/permissions, new by 2026-12-22) | `LicensedBibles.allowsSpeech` is false for the ESV: Memorize's Read and listen shows no Listen button for an ESV verse and doesn't even start the text-to-speech engine, saying instead that Crossway doesn't allow text-to-speech (`practice_read_no_speech`). That screen is the app's only use of `TextToSpeech`. The phone's own screen reader (TalkBack) is the person's accessibility tool, not something the app powers |
| **Don't share or publish the key** | It's only on the server (above), never in the APK, the repo or CI |
| "ESV" and "English Standard Version" are Crossway's trademarks | Used only to name the version |
| Crossway may revoke the key at its sole judgment, or end the service | Remove the ESV in an update: take it out of `LicensedBibles`/`EsvBible` and delete its saved chapters at startup, as `YouVersionBibles.isWithdrawn` does |
| Terms of Service: Illinois law, Cook County courts, claims within one year; terms can change without notice | Reread them with the yearly check below |
| Audio (`/v3/passage/audio/`) | Not used. The API docs give no terms for it beyond the permissions page's audio rules; it would need its own look first |

## Lockman Fast-track Bible License v1 (accepted 2026-11-21)

Covers LBLA, NBLA, NASB 2020, NASB 1995 and AMP. Full text: [Google Doc](https://docs.google.com/document/d/1DOsHZz5GzDs0L9Yy5BTU7IdANPmzTtXuQuI-TVkg0VY/edit).
It takes effect after YouVersion vets the app, and either Lockman or YouVersion can end it with
30 days' notice. It ends by itself if a condition stops being met. California law.

| Condition | How the app meets it |
|---|---|
| Text only in an app that gets it through the YouVersion Platform | `YouVersionBibleSource` |
| "Live data connection or download to the user's device" | Chapters are kept on the phone after they're read, and the next ones are read ahead slowly on Wi-Fi (#384) |
| Requests stay low (the limit is per key and unpublished) | Compare (#436) fetches at most 4 unsaved licensed chapters by itself (`MAX_COMPARE_UNSAVED_LICENSED`), 3 at a time; the rest say "Tap to load". A 429 shows the calm "try again in a minute" on that card and pauses the read-ahead. Compare only shows text; it never sends it anywhere |
| Downloading a large part for use outside the app must be difficult | Text stays in the app's private database; nothing exports a book or more |
| Completely free: no charges, no membership fees, **no third-party advertising** | The app's rule; see Donations below |
| A clickable link to lockman.org and the license's copyright notice, conspicuous | The chapter credit shows the notice word for word (`YouVersionBibles.kt`) and a lockman.org link |
| Quoted verses: the version's tag after them, linked to lockman.org | Copy, Share and the daily verse share add `https://www.lockman.org` after the reference. Next to AI answers (#383), the tag on each verse card, search-by-meaning result, Key passage and asked-about passage is a link to lockman.org (`appendVersionTag`). Compare (#436) shows each licensed card with its tag linked to lockman.org and the notice word for word (`LicensedTextCredit`, as on Home) |
| **AI usage** (Lockman's [permission page](https://www.lockman.org/permission-to-quote-copyright-trademark-information/), "AI Usage & Attribution"): AI apps may quote up to 1,000 verses per answer for search, citation, RAG and grounding, with the version's tag; no training | Within it: cards show at most an answer's cited passages, search by meaning at most 20 verses, each tagged. The text is never used for training, and isn't sent to the AI at all (YouVersion's stricter rule above) |
| Promote Lockman, e.g. by the link | The link above |
| Notify Lockman of website URLs | Not applicable (app only). Do it if a website ever shows the text |
| Trademarks (LBLA, NBLA, NASB, AMP) only to name the version | Only as version labels |
| **Every year, by the end of February, report how many copies were distributed the previous calendar year** | See "Yearly duties" |

### Home's verse card and shared images (#434, checked 2026-11-28)

The question: may Home's verse of the day card show only "Psalm 23:1 · NASB", leaving the full
notice to the reader's chapter credit? Read the license text (the Google Doc above, titled "The
Lockman Foundation Free Distribution Permission Agreement") and the
[permission page](https://www.lockman.org/permission-to-quote-copyright-trademark-information/):

- The license wants the link and notice "in a conspicuous place in THE LICENSED WORKS", and
  allows the tag alone only "When it is not practical to display the whole copyright notice",
  with the tag linked to lockman.org.
- The permission page says "For web pages or apps the full copyright notice must be used",
  with lockman.org as a link. For artwork, the notice may go "on a tag, on the back, on the
  packaging, or wherever convenient", which still means the full notice.
- Neither names a home-screen card or a shared image, and neither says when the full notice is
  "not practical".

**Decision: not clearly allowed, so the notice stays on Home.** It moved out of the card's image
into one line under it (`VerseCardNotice` in `HomeView.kt`): the version's tag linked to the
publisher, then the notice word for word, ellipsized until tapped. This applies to every licensed
version (`LicensedBibles`), which also covers Crossway's "notice and a link on each page" for the
ESV. The NET Bible, an ordinary download, is credited the same way since #617: its license
(netbible.com/copyright, read 2026-12-28) wants "(NET)" at the end of each quotation, linked to
netbible.org in apps, and its notice with the text (`NetBible.kt`). The catalog calls it "NETB".
**Shared, saved and wallpaper images are unchanged**: they still carry the full notice in the
image, since a picture can't carry a link. Until 1.10 they stopped at four lines, which cut the
ESV's; now every line is drawn, in slightly smaller text when the verse needs the room (#606,
`VerseImageNoticeTest`, which a new licensed version joins by itself). Showing only the tag on Home would need Lockman's
written OK (their Permission to Quote request form); that is the developer's call.

## MissionAssist Fast-track Bible License v1 (accepted and withdrawn 2026-11-21)

It covered the EasyEnglish Bible 2024. Full text: [Google Doc](https://docs.google.com/document/d/1EQdlm24Y419Lb38Ih5_GxQRGKaZ-FIaVicTG5zLDDII/edit).
EasyEnglish was taken out before it shipped (#381): this license bars using the text "to produce
personalized content through AI", so it couldn't join the Lockman versions in Bible Helper and
search-by-meaning answers, and one version wasn't worth a different experience.

**The license stays accepted, unused (decided 2026-11-21).** The portal has no way to deselect an
accepted license: "Your licenses" lists it read-only, and the app's settings have no choice of
Bibles. It binds only use of the text, which the app no longer makes, so it costs nothing. To end it
anyway, send 30 days' written notice to agreements@easyenglish.bible (its section 5).

BroadStreet, Wycliffe and likely SIL, Biblion, Hawaii Pidgin Bible and EIB use the same template.
Before accepting any of them, know what it asks:

- Royalty-free display, storage and distribution in the app; users may read it online and offline.
- No edits to the text, which is used in the form the API gives. **All footnotes** must be included
  and accessible.
- "Industry standard encryption" against unauthorized copying. Android's device encryption and the
  app's private storage may be enough; if not, SQLCipher is free.
- **No use of the text to produce personalized content through AI**, which keeps it out of Bible
  Helper and search by meaning, including their verse cards.
- No printing. Cross-marketing is allowed both ways without implying sponsorship.
- They can end it at any time by written notice; we by 30 days' notice (the license also names
  deselecting it in the portal, which the portal doesn't offer for an accepted license).
  Oklahoma law. They may receive aggregate, de-identified usage statistics.

## Audio (#367, #432)

Chapter audio streams from [bible.helloao.org](https://bible.helloao.org)'s own copies
(`audio.bible.helloao.org`, free, no key, no published limit). The list is
`app/src/main/java/com/application/bibleapp/data/model/ChapterAudio.kt`. If a file stops
answering, the player says it couldn't play it and the text is untouched.

| Version(s) in the app | Recording | Terms | Credit in the player |
|---|---|---|---|
| BSB | Bob Souer, Barry Hays | CC0 1.0 ([bereanbible.com/audio](https://bereanbible.com/audio/)), checked 2026-11-19 | "Read by" the narrator |
| KJV (bundled and `eng_kjv`), RV1909 (`spa_r09`), Korean 1910 (`kor_old`), Chinese Union (`cmn_cuv`, `cmn_cu1`; Mandarin and Cantonese), Luther 1912 (`deu_l12`, all but 76 chapters, see below) | [Wordproject](https://www.wordproject.org/) | See below | "Recording by Wordproject", plus links to wordproject.org and Wordproject's audio app, on every chapter |

**Wordproject.** Its [copyright page](https://www.wordproject.org/contact/new/copyrights.htm)
says it claims no rights over the Bible texts it narrated (these five are public domain), and has
one rule for audio: apps must not link a whole audio Bible to *its* servers (bandwidth), and
should link to its website and its audio app instead. The app never touches Wordproject's servers:
HelloAO serves its own copy.

- **2026-12-05:** the developer emailed contact_1@wordproject.org (the address on its contact and
  copyright pages), asking whether TreasuredWord may play these recordings from HelloAO's copies,
  credited on every chapter with links to its site and app, and how to word the credit.
- **No reply by 2026-12-19**, the two weeks given. As decided in #432, the recordings shipped with
  the credit and both links ([Play Store id](https://play.google.com/store/apps/details?id=com.WordProject.HolyBible)
  `com.WordProject.HolyBible`, from the copyright page, checked 2026-12-22). If Wordproject
  objects later, take the versions out of `ChapterAudio.kt`; the KJV fallback is Public Domain
  Audio Bibles' recording (see #432).
- **Checked 2026-12-22**, by a script outside the unit tests: all 1,189 chapters answer for every
  recording (a range request per file), and every chapter's length tracks the KJV recording's, so
  each file reads the chapter the app shows. Two known text gaps in HelloAO's Korean 1910
  (1 Peter 5 missing, parts of Psalm 118 and Colossians 4, #538) are the text's, not the
  recording's: the audio reads those chapters in full.
- **Luther 1912, added 2026-12-23 (#537)** with the same credit and links, as decided
  for the other Wordproject recordings after the email went unanswered (the text is public
  domain). HelloAO's Luther text uses the KJV's chapter
  breaks, but the recording follows Luther's own, so at each break where the two differ some
  verses are read in the neighbouring chapter's file. The app plays **1,113 of the 1,189
  chapters**: both chapters on either side of every such break get no Listen button, and
  listening through a book stops before them, with a line in the player saying that chapter has
  no recording in this version (moving the reader onto one closes the player with the same
  message). The list is `app/src/main/java/com/application/bibleapp/data/model/LutherChapterBreaks.kt`.
  It was built from data: every chapter's recording length against the KJV recording's, scaled by
  the two texts' lengths. A moved break shows as a long chapter next to a short one, and every
  such pair in the Bible falls on one of Luther's known breaks (Numbers 16/17 0.68×/2.15×,
  1 Kings 4/5 0.55×/1.74×, Leviticus 5/6 1.57×/0.77×, Job 40/41, Nehemiah 3/4, Exodus 7/8,
  1 Chronicles 5/6, Zechariah 1/2, Hosea 1/2, Malachi 3/4). A one-verse move is too small to
  measure, so every Luther break is excluded whether it showed or not. Excluded:
  Genesis 31–32; Exodus 7–8, 21–22; Leviticus 5–6; Numbers 16–17, 29–30;
  Deuteronomy 12–13, 22–23, 28–29; 1 Samuel 20–21, 23–24; 2 Samuel 18–19; 1 Kings 4–5;
  2 Kings 11–12; 1 Chronicles 5–6; 2 Chronicles 1–2, 13–14; Nehemiah 3–4, 9–10; Job 40–41;
  Ecclesiastes 4–5; Song of Solomon 6–7; Isaiah 8–9, 63–64; Jeremiah 8–9; Ezekiel 20–21;
  Daniel 3–6; Hosea 1–2, 11–14; Joel 2–3 (the app's Joel 3, Luther's Joel 4, has no file at all);
  Jonah 1–2; Micah 4–5; Nahum 1–2; Zechariah 1–2; Malachi 3–4; Revelation 12–13. The New
  Testament's other differences (Acts 19, Romans 16, 2 Corinthians 13, 3 John) only number verses
  differently inside one chapter, so those play. Not yet checked by ear: the start and end of a
  few kept chapters next to the excluded ones.

**Left out:**

| Voice | Why |
|---|---|
| BSB `david` | Not named on the BSB's CC0 page |
| Chinese `mandarin` (HelloAO) | No license written down anywhere; only a voice whose license is recorded here ships |
| `cmn_cuvmps`, `cmn_cuvmpt` (CUV Modern Punctuation) | The text is CC BY-NC-ND, so no recording is mapped to it |
| Luther 1912 (`deu_l12`, Wordproject): 76 chapters | The recording splits them where Luther does, not where the app's text does (#537, listed above) |
| Lockman versions | No audio from their source yet (#432's comments) |

## Pending requests

### American Bible Society: RVR1960, CEV, GNT and audio (#376)

- **Sent 2026-12-05** by the developer, from their own email, to licensing@americanbible.org: ABS's
  Permission Request Form (the 2015 PDF linked from
  [ABS's rights and permissions page](https://bibles.com/pages/american-bible-society-rights-and-permissions))
  and a cover email. ABS has no online application.
- **Asked for:** the RVR1960, the CEV and the GNT (the three versions ABS manages), their audio
  recordings, and any other Spanish Bible Society version ABS can license (DHH, TLA, RVC, RVR1995),
  or who to ask for them.
- **Uses described, for each version:** the complete text with headings and footnotes, kept on the
  phone for offline reading in private storage with no export of whole books; search, highlights and
  notes; copying or sharing single verses with the notice; the notice on every chapter; and verses
  shown word for word next to Bible Helper's answers, never sent to an AI model or used for
  training. It asks whether ABS would allow the text in the AI's prompt, and under which conditions.
  If not, these become no-AI versions (`LicensedBibles.allowsAi`), like the ESV.
- **Money:** the request says the app earns nothing and can't pay royalties or an advance, and asks
  for a free non-commercial license. ABS says full-translation licenses may involve "royalties,
  royalty advance, or other usage fees" and are weighed case by case on "ministry value". **A paid
  offer can't be accepted** (everything must be free; see Donations below).
- **The text would come from ABS:** its form says every licensee must use ABS's own databases, so
  the email asks how ABS supplies text and audio (a file or an API) and in what format.
- The form's projections: 0 dollars, about 200 / 500 / 1,000 installs over three years
  (Play Console showed 11 new installs and 15 monthly active devices in the 28 days before).
  One personal credit reference was given, with "further references available on request".
- **When ABS answers:** record the reply and date here and in #376. If it's a license, read it before
  building anything: AI use, offline storage, display limits, notices, reporting duties, how it ends.
  Then add the version through the app's licensed-Bible path, with its notice and `allowsAi` set from
  the license. The privacy policy needs updating only if the text comes from a new server.
- Public fair use without permission (up to 500 verses, under half of any book) doesn't cover a
  phone app: ABS lists phone apps as needing written permission.

## Decided against, or deferred

| Version(s) | Decision (2026-11-21) | Why | What it would take |
|---|---|---|---|
| **RVR1960** (Sociedades Bíblicas Unidas) | Not offered; **license requested 2026-12-05** | Not on the YouVersion Platform for other apps, only in YouVersion's own Bible App (rechecked 2026-12-05), and not on API.Bible | A direct license from American Bible Society. On 2026-11-21 the developer decided not to write to publishers; on 2026-12-05 they changed that for ABS's versions. See "Pending requests" below (#376) |
| **NTV, NLT** (Tyndale) | Not offered | Not on the Platform | A direct license from Tyndale House. Not requested (#376) |
| **NKJV** (Thomas Nelson / HarperCollins) | Not offered | Not on the Platform | A direct license from HarperCollins Christian Publishing. Not requested (#376) |
| **NIV, NIrV, NVI** (Biblica) | Deferred | Biblica's agreement is heavy for a fast-changing app: Biblica's written approval before every new or enhanced version of the app, a display limit, footnotes, encryption, a yearly audit, shipping within 12 months, destroying copies within 72 hours if it ends, Colorado arbitration. **Its terms are confidential once accepted**, so they're not summarized here | **Not now** (developer, 2026-11-21; #375 closed). Accept it in the portal only after the app's pace slows, ideally after asking Biblica in writing how the approval clause applies |
| **The Passion Translation** (BroadStreet) | Not offered | A loose paraphrase by one translator that adds wording, widely criticized; YouVersion lists it "In Review", 51 books | — |
| **Wycliffe** (1,037 Bibles) | Not offered; license not accepted | No complete Bible in any of the app's languages: English/Spanish ones are partial (29 and 39 books), and in the other app languages there is only a 12-book French model translation (#379, 2026-11-27) | Recheck yearly, below |
| **SIL, Biblion, Hawaii Pidgin, EIB** | Not offered; licenses not accepted | None in the app's languages (SIL's 8 are minority-language portions; the others are Czech, Hawaii Pidgin and Polish) (#379) | Recheck yearly, below |
| **EasyEnglish 2024** (MissionAssist) | Removed before release (#381) | Its license bars AI use of the text (see above), so it would be the one licensed version without verse cards in AI answers | — |

### The app's other languages (#379, checked 2026-11-27)

Every Bible behind each publisher license on the Platform was listed (`GET /v1/licenses` gives
each license's Bible ids; bible.com's public version metadata gives each one's language and books):
1,120 Bibles under nine licenses. For German, French, Portuguese, Indonesian, Filipino, Swahili,
Korean and Chinese, the only complete licensed Bibles are **Biblica's**:

| Language | Biblica on the Platform | Already free on bible.helloao.org |
|---|---|---|
| German | Hoffnung für alle (Hfa) | Luther 1912, Elberfelder (ELO, ELBBK), Schlachter 1951, Textbibel |
| French | La Bible du Semeur 2015 (BDS) | Louis Segond 1910, Darby, Ostervald, néo-Crampon Libre |
| Portuguese | NVI (2011 and 2023), Nova Bíblia Viva, O Livro (Portugal) | Bíblia Livre, World Portuguese Bible, ONBV |
| Indonesian | Firman Allah Yang Hidup (New Testament only) | AYT, Plain Indonesian (48 books), New Testaments |
| Filipino | Ang Salita ng Diyos 2025 | Biblica's open edition of the same (ASD), ULB, Ang Dating Biblia 1905 |
| Swahili | Neno 2025 | Biblica's open edition of Neno, ONMM, ULB |
| Korean | Korean Living Bible 1985 | Korean Bible 1910 |
| Chinese | Chinese Contemporary Bible 2022 (Simplified) and 2023 (Traditional) | Biblica's open CCB, Chinese Union Version, Chinese Standard Bible |

Wycliffe and SIL, the reason #379 was opened, have nothing complete in these languages. **Decision
(developer, 2026-11-27): accept no license for them.** Biblica stays deferred as decided on
2026-11-21 (see its row above); if it's ever accepted, these are the versions it would add, each
needing its AI terms read first (`allowsAi`).

Doctrinal check for any future version: the translation must be a faithful, complete Bible from a
recognized Christian translation team (not one person's paraphrase), and fit YouVersion's Core
Beliefs, which the app confirmed to YouVersion.

## Donations, ads and purchases

**Decision (2026-11-21): no donations, ads, purchases or subscriptions while the licensed versions
are offered.** Lockman requires distribution "completely free of charge" with no third-party ads;
the Platform terms and app registration say non-commercial; Biblica's license forbids using its
text in connection with soliciting contributions. Before adding any of these, remove the licensed
versions or get each publisher's written permission. API.Bible and the ESV API also count
fundraising as commercial use; Crossway's ESV API conditions name donations, advertising and
sponsorships.

## Privacy

Reading a YouVersion version sends YouVersion the translation and chapter, the app's key and the
device's IP address, never account data. Word search in one sends the words searched (#382).
Reading the ESV (#377) sends **our server** the chapter, and word search in it the words searched,
without the account (the request carries no sign-in) and without anything kept or logged; the
server asks Crossway, so Crossway sees our server's address, never the reader's (since
2026-12-23; before that the phone asked Crossway directly). Listening to an ESV chapter (#422)
sends our server the chapter the same way, then streams the recording from Crossway's audio
server, which sees the device's IP address, as for any streamed recording (bible.helloao.org's too). `docs/privacy-policy.md` says so
(effective 2026-12-23).
The Play Console **Data safety** form must list it: data shared with a third party is none of the
user's personal data beyond the IP address that every web request carries, so it's the same answer
as for bible.helloao.org, but recheck the form whenever this changes (as with the ESV, #377).

## Yearly duties

| When | What | Where |
|---|---|---|
| **By the end of February** | Lockman: report the number of copies distributed in the previous calendar year. Use Play Console → Statistics → new installs ("device acquisitions") for 1 January–31 December. Send it through Lockman's [Email Us form](https://www.lockman.org/email-us/), or by post to The Lockman Foundation, PO Box 2279, La Habra, CA 90632-2279. Note the date sent in the reminder issue | A workflow (`.github/workflows/lockman-annual-report.yml`) opens a reminder issue every 1 February |
| Once a year (with the report) | Recheck this file: Platform terms, each license's text (links above), whether RVR1960/NTV/NLT/NKJV became available on the Platform (and any reply from ABS, above), whether Wycliffe or SIL now have complete Bibles in the app's languages (`GET /v1/licenses`, #379), the notices in `YouVersionBibles.kt`, and Crossway's ESV API conditions, permissions page and notice (`EsvBible.NOTICE`, the "ESV Text Edition" year) | — |
| When YouVersion or a publisher writes | Apply notice changes or security updates; answer termination notices by removing the version | — |

## Technical notes

- The server's `EsvApiClient` (#377): `GET /v3/passage/html/?q=BBCCC001-BBCCC999` for one chapter
  (verse ids, so one-chapter books need no special name), header `Authorization: Token <key>`;
  `GET /v3/passage/search/?q=…&page-size=100&page=N` for word search, which returns each verse's
  text. The app's `EsvBibleSource` calls our server's `/api/v1/esv/…` routes (docs/api_contract.md)
  and parses the HTML itself (`EsvHtmlParser`); it asks `GET /api/v1/esv/status` twice a day, in
  the background, and offers the ESV only once that says yes. Adding the ESV saves the KJV's book names and verse counts (the API has no index); a
  chapter's count is corrected when it's first fetched. Its tests use made-up text and markup.

- `YouVersionBibleSource`: `GET /v1/bibles/{id}/index` once per version (book names and verse
  counts), `GET /v1/bibles/{id}/passages/{BOOK.CHAPTER}?format=html` per chapter, `GET /v1/bibles/{id}`
  for the copyright line when the license prescribes none.
- `YouVersionHtmlParser` turns the HTML into the same verses and footnotes as a helloao download.
  Its tests use made-up text: **never copy licensed Scripture into this public repository**, not
  even as test fixtures.
- Saved chapters keep the shape the parser gave them. If the parser changes how it reads the HTML,
  clear the saved chapters of the YouVersion versions in the same release (delete their rows in
  `downloaded_verses`/`downloaded_footnotes`; the book list stays), so they're fetched again.
- Word search in a YouVersion version uses `GET /v1/search-verses?bible_id=…&query=…&user_intent=text`
  (#382), which returns references only, most relevant first, 99 a page (the API's most). `LicensedWordSearch`
  resolves 8 at a time, one batch after another while Search is on screen (#636): from saved
  chapters, else by fetching and saving the chapter as the reader does, 3 at a time. One search
  looks at about 500 references at most, so it makes at most 6 search requests and, with none of
  the chapters saved, about 500 chapter requests; a rarer word makes far fewer, and the same search
  again almost none. The first 429 stops it until the reader taps Retry. YouVersion lists verses that only relate to the words after the ones
  that have them; those are dropped, matched as the phone's own search matches.
  It puts verses with a longer word ("wickedness" for "wicked") among them, so when its list ends the saved
  chapters' own matches are added below it, with no request and up to the same 500 (#659). Offline, or on a 429
  or other failure, it searches the saved chapters instead and says so (#378). The license texts
  put no limit on search, and YouVersion offers this endpoint for licensed Bibles.
