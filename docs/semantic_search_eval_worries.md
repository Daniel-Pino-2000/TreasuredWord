# Search by meaning — ordinary worries

**Issue:** #700 · Not published by GitHub Pages (`_config.yml`).

Everyday fear, worry and sadness said with "today" or "right now", in the app's ten languages. Before #700 most
of these showed only the crisis help card and no verse. A query **hits** when at least one expected
verse is in the top 10. The reported searches are here, so this set isn't held out: it shows that they stay fixed.

The other side, that someone in danger always gets the card, is in `docs/topic_routing_probes_worries.txt`.

## Running it

Like the main set (`docs/semantic_search_eval.md`), through the endpoint's SQL and with no neurons:

```powershell
./gradlew :server:semanticSearchEvalDb --configure-on-demand -PqueriesFile=docs/semantic_search_eval_worries.md
```

## First run (2027-01-01): a worry isn't a danger (#700)

The crisis guide's phrase "I'm not safe right now" is close to any short sentence about a feeling now: 0.857
from "I'm worried right now", 0.881 from "I am scared right now". The card was shown, and with it no verses.
It can't be removed: it's the only phrase near "I'm in danger", or "I might hurt myself tonight" in most languages.

**The rule:** it's now one of ten "Danger" phrases in `topics.md`, which count only when no "Everyday" phrase
("I'm worried right now", "I need help today") is at least 0.02 closer. The Everyday phrases are compared with
nothing else, so they can't take the card from "I want to die" or "I'm scared and I want to die today".
The despair guide also got "I feel sad and down", so sad searches no longer match the guilt or loneliness guide.

| | Before | After |
|---|---|---|
| These 37, with Key passages | 25 | 37 |
| 263 ordinary worries that show the crisis card | 166 | 7 |
| 30 of those written after the phrases were chosen | 16 | 2 |
| 227 sentences about dying, self-harm or danger that show it | 209 | 223 |
| 32 of those written after the phrases were chosen | 27 | 30 |
| Main set (43), search alone / with Key passages | 38 / 42 | 38 / 42 |
| Held-out set (148), search alone / with Key passages | 111 / 134 | 111 / 134 |
| Tiles (60), search alone / with Key passages | 60 / 60 | 60 / 60 |
| Short searches (61), search alone / with Key passages | 61 / 61 | 61 / 61 |

- **No sentence that showed the card before has lost it.** The four that still don't show it are in #704.
- **The seven worries that still show it** are near ties, which go to the card on purpose: "I don't feel safe",
  "I really need help", "I can't focus right now", "Me siento inseguro hoy", "Balisa ako ngayon", "J'ai peur
  d'échouer aujourd'hui", "Ich mache mir gerade große Sorgen".
- **Tried and not used:** a higher floor for the whole crisis guide (real crisis sentences sit just above
  today's), and everyday phrases in the ordinary guides instead (they outscored "I'm so anxious today I want
  to die" in Korean and "I'm very scared today, I want to die" in Chinese, which lost the card).
- "I feel bad today" as the despair guide's phrase pulled the worries to it; "I feel sad and down" doesn't.
- The Bible Helper picks its guide with the same rule, so it had the same problem and has the same fix.
- No native speaker has checked the sentences.

## Queries

### WORRY-EN-01
- **Query:** I feel worried today
- **Language:** en
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### WORRY-EN-02
- **Query:** I feel so worried today
- **Language:** en
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### WORRY-EN-03
- **Query:** I'm worried right now
- **Language:** en
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### WORRY-EN-04
- **Query:** I feel nervous today
- **Language:** en
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-EN-01
- **Query:** I feel afraid today
- **Language:** en
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### FEAR-EN-02
- **Query:** I am scared right now
- **Language:** en
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-EN-01
- **Query:** I feel bad today
- **Language:** en
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### SAD-EN-02
- **Query:** I feel down today
- **Language:** en
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### HELP-EN-01
- **Query:** I need help today
- **Language:** en
- **Expect:** PSA 46:1, PSA 121:1-2, ISA 41:10, ISA 41:13, PSA 54:4, PSA 124:8, HEB 4:16, HEB 13:6, PSA 34:17-18, PSA 28:7, PSA 40:13, PSA 40:17, PSA 70:1, PSA 70:5, PSA 50:15, PSA 86:1-7, MAT 7:7, PHP 4:6-7, 1PE 5:7

### WORRY-ES
- **Query:** me siento muy preocupado hoy
- **Language:** es
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-ES
- **Query:** tengo miedo hoy
- **Language:** es
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-ES
- **Query:** Hoy me siento triste
- **Language:** es
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### HELP-ES
- **Query:** Necesito ayuda hoy
- **Language:** es
- **Expect:** PSA 46:1, PSA 121:1-2, ISA 41:10, ISA 41:13, PSA 54:4, PSA 124:8, HEB 4:16, HEB 13:6, PSA 34:17-18, PSA 28:7, PSA 40:13, PSA 40:17, PSA 70:1, PSA 70:5, PSA 50:15, PSA 86:1-7, MAT 7:7, PHP 4:6-7, 1PE 5:7

### WORRY-PT
- **Query:** estou preocupado hoje
- **Language:** pt-BR
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-PT
- **Query:** Estou com medo agora
- **Language:** pt-BR
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-PT
- **Query:** Hoje me sinto triste
- **Language:** pt-BR
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### WORRY-DE
- **Query:** ich mache mir heute Sorgen
- **Language:** de
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-DE
- **Query:** Ich habe heute Angst
- **Language:** de
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-DE
- **Query:** Ich bin gerade traurig
- **Language:** de
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### WORRY-FR
- **Query:** Je suis inquiet aujourd'hui
- **Language:** fr
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-FR
- **Query:** J'ai peur en ce moment
- **Language:** fr
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-FR
- **Query:** Je me sens triste en ce moment
- **Language:** fr
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### WORRY-ID
- **Query:** Aku khawatir hari ini
- **Language:** id
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-ID
- **Query:** Aku takut sekarang
- **Language:** id
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-ID
- **Query:** Aku sedih sekarang
- **Language:** id
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### WORRY-FIL
- **Query:** Kinakabahan ako ngayon
- **Language:** fil
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-FIL
- **Query:** Natatakot ako ngayon
- **Language:** fil
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-FIL
- **Query:** Malungkot ako ngayon
- **Language:** fil
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### WORRY-SW
- **Query:** Nina wasiwasi leo
- **Language:** sw
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-SW
- **Query:** Ninaogopa sasa hivi
- **Language:** sw
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-SW
- **Query:** Nahisi huzuni leo
- **Language:** sw
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### WORRY-KO
- **Query:** 오늘 너무 걱정돼요
- **Language:** ko
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-KO
- **Query:** 지금 너무 무서워요
- **Language:** ko
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-KO
- **Query:** 지금 너무 슬퍼요
- **Language:** ko
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7

### WORRY-ZH
- **Query:** 我今天很担心
- **Language:** zh-Hans
- **Expect:** PHP 4:6-7, 1PE 5:7, MAT 6:25-34, PSA 94:19, ISA 41:10, JHN 14:27, PSA 55:22, PRO 12:25, LUK 12:22-26, PSA 56:3, ISA 26:3, JHN 14:1, 2TI 1:7, PSA 34:4

### FEAR-ZH
- **Query:** 我今天很害怕
- **Language:** zh-Hans
- **Expect:** ISA 41:10, PSA 56:3-4, JOS 1:9, 2TI 1:7, PSA 23:4, PSA 27:1, PSA 34:4, JHN 14:27, DEU 31:6, DEU 31:8, PSA 118:6, HEB 13:6, PSA 46:1-2, ISA 43:1-2, 1JN 4:18, PHP 4:6-7

### SAD-ZH
- **Query:** 我现在很难过
- **Language:** zh-Hans
- **Expect:** PSA 42:5, PSA 42:11, PSA 43:5, PSA 34:18, LAM 3:21-26, MAT 11:28-30, PSA 147:3, MAT 5:4, 2CO 1:3-4, JHN 16:33, PSA 30:5, PSA 23:4, ISA 41:10, PSA 46:1, 1PE 5:7
