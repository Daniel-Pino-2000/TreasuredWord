# Deploying the server (Phase 5)

Stack: [Render](https://render.com) runs the Ktor app as a Docker container (free web service
tier, no payment method required at all — this is why it was picked over Fly.io, which now
requires a card on file even for its free allowance); [Neon](https://neon.tech) is the production
Postgres. See the root `Dockerfile`/`render.yaml` for the actual build/run config.

Tradeoff worth knowing up front: Render's free tier spins the service down after 15 minutes with
no traffic. The first request after that takes ~30–50s to wake it back up; everything after is
normal speed. That's the cost of "genuinely cannot be billed."

Since #280 the **Keep server awake** workflow (`.github/workflows/keep-server-awake.yml`)
requests `/health` every 10 minutes, so it rarely sleeps: with few users, most Bible Helper
questions used to land on a sleeping server and wait about a minute. Its free limits:
- Render gives **750 free instance hours a month** per workspace; this service awake all month
  uses at most 744. **Before adding a second free Render service, turn the workflow off**
  (Actions tab → Keep server awake → ⋯ → Disable workflow), or the workspace runs past 750 and
  Render suspends the free services until the next month. Nothing is charged either way.
- GitHub may start scheduled runs a few minutes late, and turns scheduled workflows off after
  60 days without a commit; turn it back on in the Actions tab.
- `/health` doesn't touch the database, so Neon still suspends when nobody uses the app.

## One-time setup

1. **Create a Render account** at [render.com](https://render.com) — GitHub login is fastest, and
   no payment method is asked for on the free plan. Claude can't create this account for you.
2. **Connect your GitHub account/repo to Render** — during account creation (or later, under
   Account Settings → GitHub), authorize Render's GitHub App and give it access to this repo
   (either all repos, or just this one — your choice).
3. **Create the service from the committed Blueprint**:
   - In the Render dashboard: **New +** → **Blueprint**.
   - Pick this repo. Render will detect `render.yaml` at the repo root automatically.
   - It shows the one service (`treasuredword`) the blueprint defines and asks you to fill in
     the env vars marked `sync: false` — `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`,
     `JWT_SECRET`. See "Every deploy" below for what values to use; you can also leave them blank
     here and fill them in afterward under the service's **Environment** tab.
   - Click **Apply**. Render clones the repo, builds `Dockerfile`, and deploys.

## Every deploy

Deploys start from GitHub Actions, not from Render itself: when a push to `main` touches the
server, `.github/workflows/server-ci.yml` runs the server tests and, only if they pass, its
`deploy` job calls Render's deploy hook for that exact commit. Render's own auto-deploy is
**Off**. It was on, but no push to `main` ever triggered it between 21 September and
27 October 2026, although the GitHub App had access to the repo (#116). Deploying from CI also
means a commit whose tests fail never reaches production. Everything below is either one-time or
only needed when a secret changes.

1. **Set the secrets**, in the Render dashboard under the service → **Environment**:
   - `DATABASE_URL` — `jdbc:postgresql://<neon-host>/<db>?sslmode=require`. Use Neon's
     **non-pooled** host (no `-pooler` in the hostname) — confirmed during Phase 5 testing that
     this avoids PgBouncer-related quirks with Flyway running DDL on every startup.
   - `DATABASE_USER` / `DATABASE_PASSWORD` — from the same Neon connection string.
   - `JWT_SECRET` — a real random value (e.g. generate one locally with
     `openssl rand -base64 48`), never the `application.conf` dev placeholder.
   - `GOOGLE_CLIENT_ID` — the Google Cloud **web** OAuth client ID for "Continue with Google"
     (#112), the same value as the app's `res/values/google_sign_in.xml`. Not a secret. Without
     it the server still runs, and `/auth/google` answers `GOOGLE_SIGN_IN_UNAVAILABLE`.
   - `GMAIL_CLIENT_ID`, `GMAIL_CLIENT_SECRET`, `GMAIL_REFRESH_TOKEN` — how the server sends
     email (verification and password-reset codes, #154) through the Gmail API, from
     TreasuredWord's own Gmail account. Free. The secret and the refresh token are secrets: only
     ever here, never in the repo, an issue or chat. How to get them: **Email: the Gmail
     sender** below.
   - `EMAIL_FROM` — that Gmail account with a name, `TreasuredWord <name@gmail.com>`. Not a
     secret. Without it or any of the three above, the server still runs and the endpoints that
     send email answer `EMAIL_UNAVAILABLE`.
   - `AI_BASE_URL`, `AI_API_TOKEN`, `AI_MODEL` — the Bible Helper's AI (#124), Cloudflare Workers
     AI on the free plan. `AI_BASE_URL` is
     `https://api.cloudflare.com/client/v4/accounts/<account id>/ai/v1`, with the account ID
     from the Cloudflare dashboard; `AI_API_TOKEN` is the Workers AI token made in #122, a
     secret; `AI_MODEL` is `@cf/google/gemma-4-26b-a4b-it`. Without any of them the server still
     runs and `/ai/ask` answers `AI_UNAVAILABLE`. The free plan's 10,000 neurons a day (about
     320 answers) can't bill: past them Cloudflare refuses with error 3036 or 4006 (both
     HTTP 429; 3040 is a passing "capacity" error instead) and `/ai/ask` answers
     `AI_RESTING` until 00:00 UTC. Error 971 (HTTP 429) is Cloudflare's API rate limit, 1,200
     requests per 5 minutes for everything on the account: `/ai/ask` answers `AI_BUSY` and
     doesn't retry (#344). Each answer's neurons are in the log (`AI provider: streamed in … ms
     (first words after … ms), … neurons`), never the question or answer. At startup each client
     makes one free request (`warmed up, HTTP …`) so the first question isn't slow (#347).
   - `AI_TOPIC_GUIDES` — `true` sends each Bible Helper question the topic guides it matches
     (#319, instructions version 16); unset or `false` (the default) keeps v5's instructions for
     every question. Not a secret. Needs the AI settings above. Matching costs one embedding
     (~0.01 neurons) a question, counted against search by meaning's daily cap of 20,000; a guided
     answer costs ~4–6 more neurons than v5's. If an embedding fails or the neurons run out, the
     question is answered with v5's instructions. The log shows `Topic guides: <count> in … ms`,
     never the question or which guides matched. With it on, the startup warm-up is one tiny
     embedding instead (`Topic guides: warmed up in … ms`), and the first match after a start
     may wait 12 s instead of 3 s, so a just-woken server doesn't skip the guide (#341): the
     first request to Cloudflare after a start takes ~8 s on the free instance. Turn it on only
     after the developer has reviewed every guide in `server/src/main/resources/ai/topics.md`.
   - `ESV_API_KEY` — Crossway's ESV API key (#377, `docs/bible-licensing.md`), a **secret**: it
     lives only here, never in the app or the repo. Set it only once Crossway has approved the
     application and the developer gives the go-ahead. Unset (as now), `GET /api/v1/esv/status`
     says `available: false` and the app doesn't offer the ESV; set, the app starts offering it
     within 12 hours of its next status check, with no app update. The server holds the key's
     60/1,000/5,000 limits itself (`esv_usage`). A refused key logs `ESV API refused the key`
     and the routes answer `ESV_FAILED`; replace the key here if Crossway revokes or rotates it.

   Saving env var changes triggers a redeploy automatically.

2. **Connect CI to Render** (one-time, or again after regenerating the hook):
   - In Render: the service → **Settings** → **Deploy Hook**, copy the URL. It's a secret:
     anyone who has it can deploy, so never put it in code, issues or chat.
   - Store it as the repo's Actions secret `RENDER_DEPLOY_HOOK_URL`: run
     `gh secret set RENDER_DEPLOY_HOOK_URL` and paste the URL when asked, or use GitHub → repo
     **Settings** → **Secrets and variables** → **Actions**.
   - In Render: **Settings** → **Auto-Deploy** → **Off**, so a commit isn't deployed twice if
     Render's own trigger ever starts working again.

3. **Deploy** happens by itself when a server change is merged to `main` and its tests pass;
   the `deploy` job in the **Server CI** run shows it. To redeploy without a new commit (after
   changing an env var, or if a deploy failed), use **Actions** → **Server CI** →
   **Run workflow** on `main`, or the Render dashboard's **Manual Deploy** button.

4. **Verify**:
   ```bash
   curl https://treasuredword.onrender.com/health
   ```
   Logs are under the service's **Logs** tab in the dashboard (or `render logs` via the CLI).
   When a release adds a migration, check the log shows Flyway's "Successfully applied" line
   for it before calling the deploy done.

## Email: the Gmail sender (#154)

The server sends codes through the Gmail API, from a Gmail account made just for TreasuredWord.
It's free: Resend, the first choice, delivers to other people only from a domain of our own, and
a domain costs money. SMTP isn't an option either, since Render's free tier blocks SMTP ports.
One-time setup, all in a browser:

1. **Create a Gmail account for the app**, e.g. `treasuredword.app@gmail.com`, not your personal
   one: the codes come from it, and its Sent folder keeps a copy of each. Turn on 2-Step
   Verification for it.
2. **Signed in as that account**, open [Google Cloud Console](https://console.cloud.google.com)
   and create a project, e.g. "TreasuredWord email". No billing account is needed. It's separate
   from the Google sign-in project (#112), so that project's consent screen stays as it is.
3. **APIs & Services → Library → Gmail API → Enable.**
4. **Google Auth Platform** (the OAuth consent screen): type *External*, app name
   "TreasuredWord email", support email the app's Gmail. Then **Audience → Publish app**, so it
   says *In production*. In *Testing*, the refresh token stops working after 7 days. No Google
   review is needed: only this one account ever authorizes it.
5. **Clients → Create client → Web application**, named e.g. "Gmail sender", with the
   authorized redirect URI `https://developers.google.com/oauthplayground`. Keep the client ID
   and secret for step 7.
6. **Get the refresh token** in [OAuth 2.0 Playground](https://developers.google.com/oauthplayground):
   the gear icon → *Use your own OAuth credentials* → paste the client ID and secret. In Step 1,
   type `https://www.googleapis.com/auth/gmail.send` in the box and **Authorize APIs**; sign in as
   the app's Gmail account. Google warns that the app isn't verified: **Advanced → Go to
   TreasuredWord email**, then **Continue**. In Step 2, **Exchange authorization code for
   tokens** and copy the **Refresh token**.
7. **Render → treasuredword → Environment**: set `GMAIL_CLIENT_ID`, `GMAIL_CLIENT_SECRET`,
   `GMAIL_REFRESH_TOKEN` and `EMAIL_FROM` (`TreasuredWord <treasuredword.app@gmail.com>`).
   Saving redeploys the server.
8. **Check it**: in the app, **Forgot password?** with your own account's email. The code should
   arrive from the app's Gmail account within a minute (check spam the first time).

**Limits** (free Gmail): about 500 emails a day. The server allows 5 codes an hour per account and
10 emails an hour per IP, far below that. If Gmail refuses one anyway, the endpoint answers
`EMAIL_UNAVAILABLE` and the app says it couldn't send the email.

**If emails stop**, the Render log says `Couldn't get a Gmail access token ... invalid_grant`: the
refresh token stopped working, because the Gmail account's password changed, its access was
removed under *Google Account → Security → Third-party connections*, or it sent nothing for six
months. Repeat step 6 and update `GMAIL_REFRESH_TOKEN`.

## Reading reported Bible Helper answers (#125)

Every answer in the app has a report button. Reports land in the `ai_reports` table without the
reporter's ID and are deleted after 90 days. Read them in Neon: the project → **SQL Editor**:

```sql
SELECT created_at, reason, language, prompt_version, comment, question, answer
FROM ai_reports
ORDER BY created_at DESC
LIMIT 50;
```

A count by reason over the last week shows whether something changed after an instructions or
model update:

```sql
SELECT reason, count(*) FROM ai_reports
WHERE created_at > now() - interval '7 days'
GROUP BY reason ORDER BY count(*) DESC;
```

Once a report has been read and acted on (an instructions change, an evaluation question added
to `docs/ai_helper_eval.md`), it can be deleted early:
`DELETE FROM ai_reports WHERE id = '<id>';`

## Reading reported searches (#402)

Under "Related by meaning" the app has a "These results didn't help" link. A report is the search,
the app's language and version, the Bible version and the references shown, stored in
`search_reports` without the user or the IP and deleted after 90 days. In Neon's **SQL Editor**:

```sql
SELECT created_at, language, bible_version, app_version, query, key_passages, results
FROM search_reports
ORDER BY created_at DESC
LIMIT 50;
```

To use one, write the verses a good result should have and add it to the held-out set
(`docs/semantic_search_eval_heldout.md`), then delete it early if you like:
`DELETE FROM search_reports WHERE id = '<id>';`

## Search by meaning: the verse tables (#287)

Migration V9 creates `search_verses` (the BSB text, with a full-text index) and
`verse_embeddings` (one bge-m3 vector per verse), and enables the `vector` extension.

**Before the first deploy with V9**, check in Neon's **SQL Editor** that pgvector is there and
new enough for `halfvec` (0.7 or later). A failed migration stops the server from starting:

```sql
SELECT name, default_version FROM pg_available_extensions WHERE name = 'vector';
```

**Local Postgres** needs pgvector too, like CI. The `postgres:18` container can't load it, so
replace it with the pgvector image (same port, user and database; the local data starts empty).
Remove the old container first (`docker ps -a` shows its name, then `docker rm -f <name>`):

```bash
docker run --name bibleapp-postgres -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=bibleapp -p 5433:5432 -d pgvector/pgvector:pg18
```

To keep the local data instead, give the new container the old one's volume
(`docker inspect <name> --format '{{json .Mounts}}'` shows it) and use the `-trixie` image:
`postgres:18` is built on Debian trixie and `pgvector:pg18` on bookworm, whose older collation
library makes Postgres warn of a "collation version mismatch" (text indexes can sort wrongly).

```bash
docker run --name bibleapp-postgres -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=bibleapp -p 5433:5432 -v <volume>:/var/lib/postgresql -d pgvector/pgvector:pg18-trixie
```

**Filling the tables** (once, after the deploy that ran V9). This is a one-off writing to the
production database, so only the developer runs it. It reads the vectors the evaluation already
paid for, in `server/build/semantic-search-eval/cache/bge-m3-bsb.vec`, so it spends **no neurons**
unless verses are missing from that cache. Neon's connection details go in the same three
variables the server uses (Neon → **Connect** → JDBC); type the password in, never save it:

```powershell
$env:DATABASE_URL = "jdbc:postgresql://<neon host>/neondb?sslmode=require"
$env:DATABASE_USER = "<neon user>"
$env:DATABASE_PASSWORD = Read-Host -MaskInput "Neon password"
./gradlew :server:loadVerseSearch --configure-on-demand -Pbible=server/build/semantic-search-eval/bsb.tsv -Plimit=100
./gradlew :server:loadVerseSearch --configure-on-demand -Pbible=server/build/semantic-search-eval/bsb.tsv
```

The first command tries 100 verses; the second loads the rest (it skips what's stored). Each prints
the tables' and the database's size before and after: expect about 87 MB for the vectors and
15 MB for the text and its index, ~10% of the free 1 GB (measured on a local pgvector
Postgres 18; the whole load took 15 s there, longer to Neon). `bsb.tsv` is made from
https://bereanbible.com/bsb.txt as `docs/semantic_search_eval.md` describes. Without the cache
(after `./gradlew clean`), the same command embeds the missing verses with Workers AI (~1,040
neurons for the BSB) if `AI_BASE_URL` and `AI_API_TOKEN` are set, and stops at the daily limit to
carry on after 00:00 UTC.

**Checking it on Neon:** with the same three variables still set,
`./gradlew :server:semanticSearchEvalDb --configure-on-demand` runs the search evaluation's 43
queries through the endpoint's SQL there. It reads only and spends no neurons; it prints the hit
rate (27 of 43 locally) and the time per query, which decides whether the vectors need an HNSW
index (#287, phase 3).

## Search by meaning: the topical index (#394)

Migration V11 creates `topic_entries` (Nave's Topical Bible's ~22,000 entries, one bge-m3 vector
each) and `topic_entry_verses` (the verses each entry names). **While they're empty, search ranks
exactly as before**, so the deploy that runs V11 changes nothing; loading them switches the
topical list on, and emptying them switches it off again:

```sql
DELETE FROM topic_entry_verses WHERE source = 'naves'; DELETE FROM topic_entries WHERE source = 'naves';
```

**Filling them** (after the deploy that ran V11, and after the verse tables above): like
`loadVerseSearch`, this writes to production, so only the developer runs it. It needs Nave's CSV
and the entries' vectors, which `semanticSearchEval -Pnaves=` paid for once (~270 neurons) and
cached as `server/build/semantic-search-eval/cache/bge-m3-naves.queries`; with that cache it spends
**no neurons**. Both are backed up outside `build/` in `~/TreasuredWord-search-data`. The CSV is
`NavesTopicalDictionary.csv` from https://github.com/BradyStephenson/bible-data (CC BY 4.0; the
credit is in `docs/bible-licensing.md`). With the same three Neon variables set:

```powershell
./gradlew :server:loadTopicSearch --configure-on-demand "-Pnaves=$HOME\TreasuredWord-search-data\NavesTopicalDictionary.csv"
./gradlew :server:semanticSearchEvalDb --configure-on-demand -PqueriesFile=docs/semantic_search_eval_heldout.md
```

The load replaces the whole index in one transaction (loading twice changes nothing) and prints
the sizes: about 63 MB for the entries and 25 MB for their verses, which takes the database from
~111 MB to ~200 MB of the free 1 GB (measured locally on 2026-11-25). The second command should
print 71 of 132 for the held-out set, as it does locally (60 of 132 with the tables empty). Locally
the topical list added ~70–120 ms a search (median 52 → 172 ms) with no vector index; if Neon is
much slower, an HNSW index on `topic_entries.embedding` is the next step.

## Switching the Bible Helper off in an emergency (#131)

If the Bible Helper starts giving harmful or badly wrong answers, or Cloudflare changes its free
plan or terms, it can be switched off for everyone without an app update:

1. Render dashboard → the service → **Environment** → delete `AI_MODEL` (leave the token where
   it is, so switching back on doesn't need a new one) → **Save and deploy**. If Render only
   saves, run **Server CI** by hand (Actions → Server CI → **Run workflow**), which tests `main`
   and redeploys it.
2. Once the deploy is live, `OpenAiCompatibleProvider.fromConfig` returns null and every
   `/ai/ask` answers `503 AI_UNAVAILABLE` (`AiRoutes.kt`), without counting the question
   against the user's 15. The app shows "The Bible Helper couldn't answer right now." Reports
   still work, and nothing else in the app changes.
3. Note on #131 (or a new issue) why it was switched off and what has to change first.

To switch it back on, add `AI_MODEL` again (`@cf/google/gemma-4-26b-a4b-it`, or whichever model
passed the last evaluation) and deploy the same way.

The same path is covered by tests: `AiRoutesTest` (no provider → `AI_UNAVAILABLE`) and the app's
`AiHelperApiTest` (`AI_UNAVAILABLE` → `AiAskResult.Unavailable`).

**Rule for every later change:** a change to `system_prompt.md`, `doctrine.md`, `topics.md`,
`AI_TOPIC_GUIDES` or `AI_MODEL` reaches users as soon as the server deploys, with no Play review in between. Run the full
evaluation (`docs/ai_helper_eval.md`) on the change and meet the release bar before merging or
changing the variable. Run it soon after 00:00 UTC: it uses about 1,700 of the same 10,000 free
neurons a day that users share.

**The development tools share production's Cloudflare account (#343).** `aiEval`, `aiEvalBlind`,
`embedTopicGuides`, `topicRoutingEval`, `semanticSearchEval` and `loadVerseSearch` use the same
`AI_BASE_URL` and token as the server, so they spend the same 10,000 neurons and the same 1,200
requests per 5 minutes. On 2026-11-16 loading verse vectors reached the rate limit, and on
2026-11-17 a day of evaluations used up the neurons: both times the Bible Helper answered "try
again" to everyone. So every tool now:

- stops at **5,000 neurons a UTC day** for development (`AI_DEV_NEURON_BUDGET` changes it), counted
  in `~/.treasuredword-dev/ai-neurons/<date>.txt` and shared by every run and worktree on this
  computer. It prints what's used when it starts, and stops like at Cloudflare's own limit;
- waits at least 300 ms between requests (~1,000 per 5 minutes at most).

The better fix is a **second free Cloudflare account** just for development, with its own token:
its own 10,000 neurons and rate limit, and production's token only in Render. Free, no card;
check Cloudflare's terms first. With one, the budget can be raised to 10,000.

## What was verified locally before writing this doc (Phase 5)

- `docker build .` from the repo root succeeds without the `:app` (Android) module present in the
  build context at all — confirmed by testing a copy of the repo with `app/` removed entirely.
- The built image, run against a real Neon database, passes `/health`, registers a user, and
  correctly applies a brand-new `V2` migration to a database that was already at `V1` — not just
  a fresh empty database.
- Rate limiting on `/auth/register`, `/auth/login`, `/auth/refresh`: the 11th request within a
  minute gets `429`, the first 10 get through. That test came from one machine, so it couldn't
  show that the limit was shared by every caller; since #162 it's per IP (`clientIp()` in
  `plugins/RateLimiting.kt`, from Cloudflare's `True-Client-IP` header on Render).
- **Real bug found and fixed**: `flyway-core` and `flyway-database-postgresql` both ship a
  `META-INF/services/org.flywaydb.core.extensibility.Plugin` file at the same path. Without
  `mergeServiceFiles()` on the `shadowJar` task (see `server/build.gradle.kts`), the packaged fat
  jar silently kept only one of them, dropping `flyway-core`'s own resource/resolver
  registrations — migrations would silently never apply in the *deployed* jar, while
  `./gradlew :server:test` (which runs against unpacked classes, never a merged jar) looked
  completely fine. Worth remembering if a future dependency upgrade reintroduces something
  similar: check `jar tf server/build/libs/server-all.jar | grep META-INF/services` after adding
  any new dependency that might also register Java services.
- Render specifically wasn't dockerfile-build-tested end-to-end the way the local `docker build`
  was (that needs an actual Render account/deploy), but Render's documented Docker deploy path is
  "point it at a Dockerfile and build," the same thing already verified locally — no
  Render-specific adaptation was needed to the Dockerfile itself.

## Once deployed: point the Android app at it

`app/src/main/java/com/application/bibleapp/data/remote/HttpClientProvider.kt`'s `BASE_URL` is
still hardcoded to `http://10.0.2.2:8080/api/v1` (the emulator's alias for your own machine).
Once there's a real `https://treasuredword.onrender.com` URL, that constant needs to change, and
the `10.0.2.2` cleartext exception in `app/src/debug/res/xml/network_security_config.xml` can go
too (HTTPS doesn't need it). Not done yet — do this once the first real deploy is live and you
have the actual URL.
