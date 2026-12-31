# Search by meaning — short searches in other languages

**Issues:** #640, #671 · Not published by GitHub Pages (`_config.yml`).

Searches of one or two words in the app's nine other languages, where matching by meaning has the
least to go on. A query **hits** when at least one expected verse is in the top 10. The reported
searches are here, so this set isn't held out: it shows that they stay fixed. Where the main or the held-out set
asks the same in another language, the expected verses are the same.

- **SENTENCE**: a whole sentence that Korean or Swahili writes in two words (#640).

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
