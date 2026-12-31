# Search by meaning — short searches in other languages

**Issues:** #640, #671 · Not published by GitHub Pages (`_config.yml`).

Searches of one or two words in the app's nine other languages, where matching by meaning has the
least to go on. A query **hits** when at least one expected verse is in the top 10. The reported
searches are here, so this set isn't held out: it shows that they stay fixed. Where the main or the held-out set
asks the same in another language, the expected verses are the same.

- **SENTENCE**: a whole sentence that Korean or Swahili writes in two words (#640).
- **FAITH, GRACE, LOVE, HOPE, SIN**: that word in each of the nine languages (#671).
- **ARTICLE, ACCENT, PATIENCE**: words with an article ("la fe") or without their accent ("peche"), and one more word.

## Running it

Like the main set (`docs/semantic_search_eval.md`), through the endpoint's SQL and with no neurons:

```powershell
./gradlew :server:semanticSearchEvalDb --configure-on-demand -PqueriesFile=docs/semantic_search_eval_short.md
```

## First run (2026-12-31): short sentences count as sentences (#640)

"어머니가 돌아가셨어요" (my mother died) matched the grief guide but is two words, so it was ranked as a
look-up and listed proverbs about parents. `GuideSteering.words` now counts a verb that is a whole
clause by itself as two words: a Korean one with a sentence's ending, a Swahili one with "I" or
"he/she has" in front. Nouns still count as one, so "하나님의 사랑" (God's love) and "가룟 유다" (Judas Iscariot) are look-ups.

An expected verse in the top 10, local Postgres:

| | Before | After |
|---|---|---|
| SENTENCE (9), search alone (MRR) | 0 (0.00) | 9 (0.94) |
| SENTENCE (9), with Key passages | 9 | 9 |
| Main set (43), search alone / with Key passages | 38 / 42 | 38 / 42 |
| Held-out set (148), search alone / with Key passages | 109 / 130 | 109 / 130 |
| Tiles (60), search alone / with Key passages | 60 / 60 | 60 / 60 |

- **Tried and not used:** counting Korean by syllables, as Chinese is counted by characters. No limit works:
  "너무 지쳤어요" (I'm so tired) has 6, and the look-ups "하나님의 사랑" and "삼위일체 하나님" (the triune God) have 6 and 7.
- Whether a guide ranks a search still needs everything else `GuideSteering` asks: a matched guide, closer than
  Nave's entries and the closest verse.
- No native speaker has checked the endings.

## Second run (2026-12-31): one Bible word is searched as its English word (#671)

"foi" (French, faith) started with Leviticus 11:14. One word is no closer than about 0.45 to any verse, and
the keywords list and Nave's entries, which carry a one-word search, are in English. A search that is one
of the words in `server/src/main/resources/search/bible_words.txt` (58 English words, nine languages),
with or without its article, is now embedded and ranked as that English word (`BibleWords`).

An expected verse in the top 10, local Postgres:

| | Before | After |
|---|---|---|
| 43 of the 52 one-word searches here, search alone | 29 | 43 |
| All 61 queries here, search alone (MRR) | not measured | 61 (0.78) |
| Main set (43), search alone / with Key passages | 38 / 42 | 38 / 42 |
| Held-out set (148), search alone / with Key passages | 109 / 130 | 111 / 134 |
| Tiles (60), search alone / with Key passages | 60 / 60 | 60 / 60 |

- "Before" leaves out the 9 queries whose own wording was never embedded (such as "la fe"): now only the
  English word is, so they need no vector of their own.
- **The word list isn't held out**: the held-out set's gains are words on it (sukacita, 성령, haki...).
- Words that already did well (Korean "믿음") give the English word's verses too.
- **Left out on purpose:** words that are also English or mean two things, and anything about dying or
  despair, so a cry for help is always matched as typed.
- **No native speaker has read the list.** It was checked against Wiktionary where that has the word.
- It costs no neurons: the English word is embedded instead of the one typed.

## Queries

### SENTENCE-KO-01
- **Query:** 어머니가 돌아가셨어요
- **Language:** ko
- **Expect:** PSA 34:18, PSA 147:3, MAT 5:4, JHN 11:25-26, JHN 11:35, 1TH 4:13-14, REV 21:4, 2CO 1:3-4, ISA 25:8, PSA 23:4, ROM 12:15

### SENTENCE-KO-02
- **Query:** 너무 지쳤어요
- **Language:** ko
- **Expect:** MAT 11:28-30, ISA 40:29-31, PSA 23:1-3, JER 31:25, PSA 62:1

### SENTENCE-KO-03
- **Query:** 직장을 잃었어요
- **Language:** ko
- **Expect:** MAT 6:31-33, PHP 4:19, PSA 37:25, ISA 41:10, 1PE 5:7

### SENTENCE-KO-04
- **Query:** 희망이 없어요
- **Language:** ko
- **Expect:** PSA 42:5, PSA 42:11, ROM 15:13, LAM 3:21-26, PSA 34:18, JER 29:11, PSA 39:7

### SENTENCE-KO-05
- **Query:** 미래가 걱정돼요
- **Language:** ko
- **Expect:** JER 29:11, MAT 6:34, ISA 41:10, PHP 4:6-7, 2TI 1:7

### SENTENCE-KO-06
- **Query:** 남자친구와 헤어졌어요
- **Language:** ko
- **Expect:** PSA 34:18, PSA 147:3, ISA 43:18-19, PHP 3:13-14, PRO 3:5-6

### SENTENCE-SW-01
- **Query:** Nimechoka sana
- **Language:** sw
- **Expect:** MAT 11:28-30, ISA 40:29-31, PSA 23:1-3, JER 31:25, PSA 62:1

### SENTENCE-SW-02
- **Query:** Nina saratani
- **Language:** sw
- **Expect:** JAS 5:14-15, PSA 41:3, ISA 41:10, PSA 23:4, 2CO 12:9, JER 17:14, PSA 46:1

### SENTENCE-SW-03
- **Query:** Ninataka talaka
- **Language:** sw
- **Expect:** MAT 19:6, MAL 2:16, MAT 19:8-9, 1CO 7:10-11, MRK 10:9

### FAITH-ES
- **Query:** fe
- **Language:** es
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-PT
- **Query:** fé
- **Language:** pt-BR
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-FR
- **Query:** foi
- **Language:** fr
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-DE
- **Query:** Glaube
- **Language:** de
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-ID
- **Query:** iman
- **Language:** id
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-FIL
- **Query:** pananampalataya
- **Language:** fil
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-SW
- **Query:** imani
- **Language:** sw
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-KO
- **Query:** 믿음
- **Language:** ko
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### FAITH-ZH
- **Query:** 信心
- **Language:** zh-Hans
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### GRACE-ES
- **Query:** gracia
- **Language:** es
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-PT
- **Query:** graça
- **Language:** pt-BR
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-FR
- **Query:** grâce
- **Language:** fr
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-DE
- **Query:** Gnade
- **Language:** de
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-ID
- **Query:** anugerah
- **Language:** id
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-FIL
- **Query:** biyaya
- **Language:** fil
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-SW
- **Query:** neema
- **Language:** sw
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-KO
- **Query:** 은혜
- **Language:** ko
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### GRACE-ZH
- **Query:** 恩典
- **Language:** zh-Hans
- **Expect:** EPH 2:8-9, ROM 3:24, ROM 5:15, ROM 5:20-21, ROM 6:14, ROM 11:6, TIT 2:11, TIT 3:7, 2CO 12:9, JHN 1:16-17, HEB 4:16

### LOVE-ES
- **Query:** amor
- **Language:** es
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-PT
- **Query:** amor
- **Language:** pt-BR
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-FR
- **Query:** amour
- **Language:** fr
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-DE
- **Query:** Liebe
- **Language:** de
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-ID
- **Query:** kasih
- **Language:** id
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-FIL
- **Query:** pag-ibig
- **Language:** fil
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-SW
- **Query:** upendo
- **Language:** sw
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-KO
- **Query:** 사랑
- **Language:** ko
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### LOVE-ZH
- **Query:** 爱
- **Language:** zh-Hans
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### HOPE-ES
- **Query:** esperanza
- **Language:** es
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-PT
- **Query:** esperança
- **Language:** pt-BR
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-FR
- **Query:** espoir
- **Language:** fr
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-DE
- **Query:** Hoffnung
- **Language:** de
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-ID
- **Query:** harapan
- **Language:** id
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-FIL
- **Query:** pag-asa
- **Language:** fil
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-SW
- **Query:** tumaini
- **Language:** sw
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-KO
- **Query:** 소망
- **Language:** ko
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### HOPE-ZH
- **Query:** 盼望
- **Language:** zh-Hans
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### SIN-ES
- **Query:** pecado
- **Language:** es
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-PT
- **Query:** pecado
- **Language:** pt-BR
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-FR
- **Query:** péché
- **Language:** fr
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-DE
- **Query:** Sünde
- **Language:** de
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-ID
- **Query:** dosa
- **Language:** id
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-FIL
- **Query:** kasalanan
- **Language:** fil
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-SW
- **Query:** dhambi
- **Language:** sw
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-KO
- **Query:** 죄
- **Language:** ko
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### SIN-ZH
- **Query:** 罪
- **Language:** zh-Hans
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### ARTICLE-ES
- **Query:** la fe
- **Language:** es
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### ARTICLE-FR
- **Query:** l'espérance
- **Language:** fr
- **Expect:** ROM 15:13, ROM 5:3-5, ROM 8:24-25, HEB 6:18-19, HEB 10:23, HEB 11:1, LAM 3:21-26, JER 29:11, PSA 42:5, PSA 62:5, PSA 71:5, PSA 130:5, 1PE 1:3, ROM 12:12

### ARTICLE-DE
- **Query:** der Glaube
- **Language:** de
- **Expect:** HEB 11:1, HEB 11:6, ROM 10:17, EPH 2:8, 2CO 5:7, GAL 2:16, ROM 3:22, JAS 2:17, JAS 2:26, ROM 1:17, ROM 5:1, MAT 17:20, PHP 3:9

### ARTICLE-PT
- **Query:** o amor
- **Language:** pt-BR
- **Expect:** 1CO 13:4-8, 1CO 13:13, 1JN 4:7-12, 1JN 4:16-19, JHN 3:16, JHN 13:34-35, JHN 15:12-13, ROM 5:8, ROM 13:10, 1PE 4:8, MAT 22:37-39, COL 3:14

### ACCENT-FR
- **Query:** peche
- **Language:** fr
- **Expect:** ROM 3:23, ROM 5:12, ROM 6:23, ROM 6:12-14, ROM 7:13-20, 1JN 1:7-10, 1JN 3:4-9, 1JN 5:17, PSA 51:2-4, PSA 32:5, JAS 1:15, JHN 8:34, HEB 3:13, JAS 4:17

### ARTICLE-ES-02
- **Query:** la paz
- **Language:** es
- **Expect:** JHN 14:27, PHP 4:6-7, ISA 26:3, ROM 5:1, COL 3:15, NUM 6:26, PSA 4:8, JHN 16:33, ROM 14:17, ROM 14:19, HEB 12:14, 2TH 3:16, PSA 29:11

### PATIENCE-ES
- **Query:** paciencia
- **Language:** es
- **Expect:** JAS 5:7-8, JAS 1:3-4, ROM 12:12, GAL 5:22, EPH 4:2, COL 1:11, COL 3:12, ECC 7:8, PRO 14:29, HEB 6:12, ROM 5:3-4
