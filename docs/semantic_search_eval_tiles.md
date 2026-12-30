# Search by meaning — the topic tiles

**Issue:** #647 · Not published by GitHub Pages (`_config.yml`).

The searches behind By meaning's six topic tiles, in the app's ten languages: the ones people are
most likely to run, so a change that makes one worse has to show. The wording is the app's own
(`search_topic_*_query` in `strings.xml`); `SearchEvalQueriesTest` fails when they differ. A query
**hits** when at least one expected verse is in the top 10. This set isn't held out: the tiles'
rule was made for exactly these searches.

## Running it

Like the main set (`docs/semantic_search_eval.md`), through the endpoint's SQL and with no neurons:

```powershell
./gradlew :server:semanticSearchEvalDb --configure-on-demand -PqueriesFile=docs/semantic_search_eval_tiles.md
```

**After rewording a tile** in the app: change it here, run `semanticSearchEval` with this file (it
embeds only the new wording, well under 1 neuron), then `./gradlew :server:tileVectors`, and commit
`server/src/main/resources/ai/tile_vectors.tsv`. Server CI doesn't run for a change to the app's
strings alone; the server file you commit makes it run.

## First run (2026-12-30): each tile has its guide (#647)

An expected verse in the top 10, local Postgres:

| | Before | After |
|---|---|---|
| Tiles (60), search alone (MRR) | 44 (0.47) | 60 (0.69) |
| Tiles (60), with Key passages (what Search shows) | 53 | 60 |
| Held-out set (148), search alone / with Key passages | 108 / 130 | 109 / 130 |
| Main set (43), search alone / with Key passages | 35 / 42 | 38 / 42 |

**Cause.** `GuideSteering` left the ordinary ranking alone when any verse was 0.70 or closer. Short
sentences about a feeling are near some verse whatever they say: "I feel alone" is 0.738 from
Psalm 102:7, "I lost someone I love" 0.706 from Psalm 31:12, "I feel anxious" 0.753 from Psalm 55:5.
In other languages the tiles also failed for two more reasons: two words or fewer ("Necesito
fuerzas"), and the wrong guide or none (Swahili "I need hope" matched divorce, Filipino "I need
forgiveness" matched grief, Portuguese "I need strength" matched none).

**What changed.**

- **The rule (`GUIDE_LEAD`):** a verse at 0.70 no longer stops the guide when the guide's phrase is
  closer than the verse by 0.15 or more. Searches in the Bible's own words keep the ordinary ranking:
  "blessed are those who mourn" is 0.19 closer to its verse than to any guide.
- **The tiles (`TopicTiles`):** a search at 0.94 or closer to a tile's gets that tile's guide, however
  short it is. The nearest search on a neighboring subject, "I feel afraid", is 0.92 from "I feel anxious".
- **Crisis (#643)** still comes first, except for a tile's own exact words (0.99): the Korean anxious
  tile scored 0.76 on the crisis guide, so the app's own button opened the crisis card.

**Good to know.**

- "I'm afraid of dying" is now ranked by the fear guide (Psalm 55:4, 56:3, 56:11, Isaiah 41:10).
  "Honor your father and mother" stays on the ordinary ranking.
- Two main-set searches lost their hit in search alone, "God feels far away and silent" and "my best
  friend betrayed me"; both keep it in the Key passages.
- Not every verse is a perfect fit: Forgiveness lists Pharaoh and Saul asking to be forgiven
  (Exodus 10:17, 1 Samuel 15:25).
- **Tried and not used:** the tile searches as "Asks" phrases of the guides. There they count from
  0.70, would draw in other "I need…" searches (as #635 saw with "I am…"), and change the Bible Helper.
- Cost: about 1 neuron, once; nothing more per search.

## Queries

## English

### ANXIOUS-EN
- **Query:** I feel anxious
- **Language:** `en`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-EN
- **Query:** I feel alone
- **Language:** `en`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-EN
- **Query:** I need forgiveness
- **Language:** `en`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-EN
- **Query:** I need hope
- **Language:** `en`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-EN
- **Query:** I lost someone I love
- **Language:** `en`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-EN
- **Query:** I need strength
- **Language:** `en`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## Spanish

### ANXIOUS-ES
- **Query:** Tengo ansiedad
- **Language:** `es`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-ES
- **Query:** Me siento solo
- **Language:** `es`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-ES
- **Query:** Necesito perdón
- **Language:** `es`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-ES
- **Query:** Necesito esperanza
- **Language:** `es`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-ES
- **Query:** ¿Cómo sobrellevar el duelo?
- **Language:** `es`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-ES
- **Query:** Necesito fuerzas
- **Language:** `es`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## French

### ANXIOUS-FR
- **Query:** Comment calmer mon angoisse ?
- **Language:** `fr`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-FR
- **Query:** Je me sens seul
- **Language:** `fr`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-FR
- **Query:** Comment recevoir le pardon ?
- **Language:** `fr`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-FR
- **Query:** Où trouver l'espérance ?
- **Language:** `fr`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-FR
- **Query:** Comment vivre le deuil ?
- **Language:** `fr`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-FR
- **Query:** Où trouver la force ?
- **Language:** `fr`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## German

### ANXIOUS-DE
- **Query:** Ich habe Angst
- **Language:** `de`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-DE
- **Query:** Ich fühle mich einsam
- **Language:** `de`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-DE
- **Query:** Ich brauche Vergebung
- **Language:** `de`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-DE
- **Query:** Ich brauche Hoffnung
- **Language:** `de`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-DE
- **Query:** Wie gehe ich mit Trauer um?
- **Language:** `de`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-DE
- **Query:** Ich brauche Kraft
- **Language:** `de`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## Portuguese

### ANXIOUS-PT
- **Query:** Estou com ansiedade
- **Language:** `pt-BR`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-PT
- **Query:** Eu me sinto sozinho
- **Language:** `pt-BR`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-PT
- **Query:** Preciso de perdão
- **Language:** `pt-BR`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-PT
- **Query:** Preciso de esperança
- **Language:** `pt-BR`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-PT
- **Query:** Como lidar com o luto?
- **Language:** `pt-BR`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-PT
- **Query:** Preciso de força
- **Language:** `pt-BR`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## Indonesian

### ANXIOUS-ID
- **Query:** Aku merasa cemas
- **Language:** `id`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-ID
- **Query:** Aku merasa sendirian
- **Language:** `id`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-ID
- **Query:** Aku butuh pengampunan
- **Language:** `id`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-ID
- **Query:** Aku butuh pengharapan
- **Language:** `id`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-ID
- **Query:** Bagaimana menghadapi duka?
- **Language:** `id`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-ID
- **Query:** Aku butuh kekuatan
- **Language:** `id`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## Filipino

### ANXIOUS-FIL
- **Query:** Pakiramdam ko balisa ako
- **Language:** `fil`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-FIL
- **Query:** Pakiramdam ko nag-iisa ako
- **Language:** `fil`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-FIL
- **Query:** Kailangan ko ng kapatawaran
- **Language:** `fil`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-FIL
- **Query:** Kailangan ko ng pag-asa
- **Language:** `fil`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-FIL
- **Query:** Paano harapin ang pagdadalamhati?
- **Language:** `fil`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-FIL
- **Query:** Kailangan ko ng lakas
- **Language:** `fil`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## Swahili

### ANXIOUS-SW
- **Query:** Nina wasiwasi
- **Language:** `sw`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-SW
- **Query:** Ninahisi upweke
- **Language:** `sw`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-SW
- **Query:** Ninahitaji msamaha
- **Language:** `sw`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-SW
- **Query:** Ninahitaji tumaini
- **Language:** `sw`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-SW
- **Query:** Nina huzuni ya kufiwa
- **Language:** `sw`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-SW
- **Query:** Ninahitaji nguvu
- **Language:** `sw`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## Korean

### ANXIOUS-KO
- **Query:** 너무 불안해요
- **Language:** `ko`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-KO
- **Query:** 외로워요
- **Language:** `ko`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-KO
- **Query:** 용서에 관한 말씀
- **Language:** `ko`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-KO
- **Query:** 소망에 관한 말씀
- **Language:** `ko`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-KO
- **Query:** 슬픔을 어떻게 이겨내나요?
- **Language:** `ko`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-KO
- **Query:** 어떻게 힘을 얻나요?
- **Language:** `ko`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11

## Chinese

### ANXIOUS-ZH
- **Query:** 我很焦虑
- **Language:** `zh-Hans`
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### ALONE-ZH
- **Query:** 我觉得很孤单
- **Language:** `zh-Hans`
- **Expect:** DEU 31:6, DEU 31:8, HEB 13:5, PSA 68:6, PSA 25:16, MAT 28:20, ISA 41:10, PSA 27:10, JHN 14:18, JOS 1:5, JOS 1:9, PSA 139:7-10, JHN 16:32, PSA 23:4, ISA 43:2, PSA 34:18

### FORGIVENESS-ZH
- **Query:** 关于饶恕的经文
- **Language:** `zh-Hans`
- **Expect:** 1JN 1:9, PSA 103:12, EPH 1:7, ISA 1:18, PSA 32:5, ACT 3:19, PSA 51:1-2, COL 1:14, MIC 7:18-19, PSA 130:4, MAT 6:14-15, EPH 4:32, COL 3:13, ACT 10:43, PSA 86:5, COL 2:13, HEB 8:12, ISA 43:25

### HOPE-ZH
- **Query:** 关于盼望的经文
- **Language:** `zh-Hans`
- **Expect:** ROM 15:13, JER 29:11, LAM 3:21-26, ROM 5:3-5, HEB 11:1, 1PE 1:3, PSA 42:5, PSA 42:11, ISA 40:31, HEB 6:18-19, PSA 62:5, PSA 130:5, PSA 71:5, ROM 8:24-25, PSA 39:7, PSA 33:18-22, ROM 15:4, PSA 43:5

### GRIEF-ZH
- **Query:** 如何面对失去亲人的悲伤？
- **Language:** `zh-Hans`
- **Expect:** PSA 34:18, MAT 5:4, PSA 147:3, 1TH 4:13-14, REV 21:4, JHN 11:25-26, JHN 11:35, 2CO 1:3-4, ROM 12:15, ISA 53:3-4, PSA 23:4, JHN 14:1-3, PSA 116:15, JHN 16:20-22

### STRENGTH-ZH
- **Query:** 关于力量的经文
- **Language:** `zh-Hans`
- **Expect:** PHP 4:13, ISA 40:29-31, 2CO 12:9-10, EPH 6:10, PSA 46:1, ISA 41:10, PSA 28:7-8, NEH 8:10, HAB 3:19, PSA 18:1-2, PSA 73:26, PSA 18:32, EXO 15:2, EPH 3:16, PSA 29:11, 1CH 16:11, PSA 138:3, PSA 118:14, PSA 105:4, ISA 12:2, DEU 31:6, JOS 1:9, COL 1:11
