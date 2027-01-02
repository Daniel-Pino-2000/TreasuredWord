# BibleApp API Contract

**Status:** Draft v1 — complete for **Auth**, **Account**, **Reading Progress**, **Notes**, and
**Highlights**: everything the roadmap's "user accounts and sync" feature needs.

This is a living document — update it *before* changing a route, not after.

---

## Conventions (apply to every endpoint below)

- **Base path:** `/api/v1`
- **Auth:** every endpoint requires `Authorization: Bearer <access token>` unless marked
  `Auth: none`. Resource endpoints (highlights, notes, reading progress, account) are implicitly
  scoped to the authenticated user — nobody can read, edit, or delete another user's data, and
  the user is never passed as a request field (it comes from the token).
- **IDs:** server-generated UUID strings.
- **Timestamps:** ISO-8601 strings, UTC (e.g. `2026-09-11T14:32:00Z`) — never epoch millis.
- **Errors:** every non-2xx response uses the shared `ErrorResponse` shape (below).

---

## Design decisions

Written down so they don't get re-litigated per-endpoint later — see
[Section 1 of the roadmap PDF](Ktor_Backend_Contract_And_Roadmap.pdf) for why this step happens
before code.

### Auth & sessions

1. **Two tokens, not one.** A short-lived access JWT (minutes, validated by the existing
   `plugins/Security.kt` scaffold) plus a longer-lived opaque refresh token, stored hashed
   server-side per session/device. A single long-lived JWT can't be revoked before it expires;
   this can — logging out actually ends that session instead of just deleting a local copy of a
   token that's still valid.
2. **Refresh token rotation.** Every call to `/auth/refresh` returns a *new* refresh token and
   invalidates the one that was just used. If an already-used refresh token shows up again later,
   that's a signal the token was copied/stolen, not normal client behavior.
3. **Tokens travel in the JSON body, not cookies.** This is a native Android client, not a
   browser — there's no cookie jar to lean on. The client stores both tokens in encrypted local
   storage (Phase 6 of the roadmap), same as any other app secret.
4. **Login failures are deliberately generic** (`INVALID_CREDENTIALS`, whether the email doesn't
   exist or the password is wrong). The API should never let a caller distinguish "wrong
   password" from "no such account" — standard defense against account enumeration.
5. **Account deletion requires re-entering the password**, not just a valid access token. A
   destructive, irreversible action deserves a stronger check than "whoever is currently holding
   the bearer token" — that token could be from a device the user no longer trusts. An account
   that uses Google sign-in can instead confirm by signing in with that same Google account
   again (#112), since an account made with Google has no password.
6. **Account deletion cascades** to every highlight, note, reading-progress record, and refresh
   token owned by that user. This isn't optional polish: Google Play's User Data policy requires
   an in-app path to delete an account and its data for any app that lets users create one, so
   this endpoint has to exist before accounts can ship at all, not just be a nice-to-have.

21. **Google sign-in finds the account by Google's account ID, then by email** (#112). The
    server checks the Google ID token itself (Google's signature, issuer, audience = our web
    client ID, expiry, and `email_verified`), never just the email the app reports. A Google
    account already linked signs in to its account even if its email changed since. Otherwise
    an account with the same email is linked to it, rather than a second account created.
    Google has verified that the person controls the inbox. If the account's email is verified
    too (decision 22), whoever set the password proved the same thing, so they're the same
    person: linking **keeps the password and every session** (#158). If it isn't verified,
    whoever set that password may not be its owner (someone can register another person's
    address and wait for them to arrive with Google), so linking hands the account to the
    Google user: **the password is removed and every existing refresh token revoked**, in the
    same transaction (#142), and it signs in with Google only until a password reset adds one.
    Access tokens already issued still work until they expire (15 minutes). Either way the
    account is verified afterwards. If that account is already linked to a *different* Google
    account, it's refused rather than taken over. Accounts made with Google have no password
    until a password reset adds one (decision 24), so password login can't match them.
22. **Emails are verified with a 6-digit code, not a link** (#148, #156). The person types the
    code into the app, so it needs no web page or deep link, and it works on whichever device
    reads the email. Each code works once, for 15 minutes and 5 tries; asking for a new one
    cancels the old one. The server stores only an HMAC of each code, keyed with the server's
    secret, since with a million possible codes a plain hash could be reversed by trying them
    all. A failed check gives the same answer whether the code was wrong, expired, used or out
    of tries. Registering doesn't send a code itself: the app calls `verify-email/send` right
    after, so a register never fails because email is down, and every email goes through the
    stricter email rate limit. Unverified accounts work fully (sync included); verification
    only matters for linking Google (decision 21) and later features that rely on the email.
23. **Sending email is limited twice** (#156): 10 emails an hour per IP address (the `email`
    rate-limit zone, much stricter than the `auth` zone's 10 a minute), and 5 codes an hour per
    account across every kind of code, so one person's inbox can't be flooded from many IPs.
    Each email also costs part of the provider's daily allowance.
24. **"Forgot password" never says whether an account exists** (#157, like decision 4).
    `password-reset/send` always answers `204`: it answers first and looks the email up
    afterwards, so neither the answer nor its timing depends on the account. Resetting needs the
    email, the newest reset code and a new password; an unknown email gets the same
    `INVALID_CODE` as a wrong code. A reset **revokes every refresh token** (every device signs
    in again), and marks the email verified, since the code reached the inbox. A Google-only
    account can use it to add a password: the code proves the inbox is theirs, as Google does.

### Reading progress

7. **Modeled as a singleton per user** (`GET`/`PUT` only — no id, no list). There's exactly one
   "where I left off," not a collection of them.
8. **The client sends its own `readAt` timestamp with every update; the server only applies it if
   `readAt` is at least as new as the stored value's `updatedAt`.** Otherwise a device that was
   offline for a while and syncs last would silently overwrite a newer position from another
   device — a visible, confusing regression ("why did it jump back to yesterday's chapter") that
   this one extra field prevents. A stale write isn't an error; the server just keeps its current
   value and returns it unchanged.

### Notes & Highlights

9. **A highlight or note covers an explicit list of verses** (`verses: List<VerseLocation>`), not
   a range. This matches the actual UX — select some verses (a contiguous passage, a couple of
   scattered cross-references, whatever) and save them as one highlight or note, shown as a
   single library card.
10. **Verses may span multiple chapters or books.** Nothing in the contract restricts a
    highlight/note to one chapter; most will stay within one passage in practice, but there's no
    artificial limit forcing that.
11. **`versionId` lives on the highlight/note itself, not per verse.** A highlight is anchored to
    the translation the user was reading in; mixing versions within one highlight isn't
    meaningful, since versification can differ between translations.
12. **Display order is a client concern.** `verses` isn't guaranteed to come back in any
    particular order; sort client-side by `(bookId, chapter, verse)` if the library needs Bible
    order.
13. **Deletions are soft, not hard** (`deletedAt: String?`). A plain `GET` returns only active
    items; passing `updatedSince` also returns tombstones for anything changed since that time,
    so a syncing device can tell "deleted" apart from "not sent yet."
14. **Highlights are recolor-only after creation; Notes allow editing both text and the verse
    list.** Recoloring is the only realistic post-creation edit for a highlight — delete and
    recreate for anything else. Notes are more often revised from a dedicated editor, so
    re-picking the covered verses is a reasonable edit, not just a fix-up.
15. **No pagination yet**, but filtering matters now that verses is a list: `GET
    .../?bookId=&chapter=` matches if **any** entry in `verses` is in that book/chapter.
16. **Server does not validate verse locations against real per-version verse counts.** The
    client already has this data (`ChapterStructure`) and is trusted to send valid ones.
17. **`verses` must be non-empty**, capped at a sane maximum (e.g. 500) as a payload guard.

### General

18. **No conflict resolution beyond last-write-wins** (reading progress's `readAt` check is the
    one deliberate exception, since a silent regression there is unusually annoying). Fine for
    one person syncing across their own devices; would need real thought if this ever became
    multi-user/collaborative.
19. **A verse belongs to at most one highlight — enforced by the client, not the server.** Like
    a real highlighter, highlighting an already-highlighted verse re-colors it rather than
    stacking a second highlight on top. Since a highlight's verse list is immutable (decision 14),
    the Android client does this by deleting each overlapped highlight and re-creating it over
    its remaining verses, in its original color, before creating the new one. The server still
    accepts overlaps (another client or an old sync could produce them); the reader then shows
    the most recent one.
20. **List responses carry the server's clock** (`serverTime`, #84). A syncing client sends it
    back as the next `updatedSince` instead of its own clock: a phone whose clock runs ahead of
    the server's would otherwise skip every change made in that gap, deletes included. It's read
    before the query runs, so anything saved while the query runs is at or after it; the Android
    client still starts its next pull a minute earlier, since re-pulling a few rows is harmless.
21. **Memorize progress never goes backwards because of an older device** (#362). Each passage's
    progress carries `progressAt`, when it was reached on the device. The server replaces stored
    progress only with strictly newer progress, and answers every create or update with what it
    kept, so a phone that was offline adopts the newer progress instead of overwriting it. A
    stale write isn't an error. Deleting a passage is still last-write-wins, like a highlight.
22. **The Memorize streak syncs as the days practiced, not as a count** (#462). Two devices can't
    be merged from "last day + days in a row" (a tablet Monday–Wednesday and a phone Thursday
    say 3 and 1; the streak is 4). A set of days merges by union, so there are no conflicts and
    no rule to pick a winner; each device works out the streak from the merged days. Days are
    the phone's local calendar dates, so the streak follows the person's own day.
23. **One verse is due a day, and a missed one stays due** (#583). Each passage's progress
    carries `dailyDay`, the last day (the phone's local date) it was picked as today's verse to
    memorize, and `dailyPassed`, whether it passed a game since. A passage is due only while it
    has a `dailyDay` and hasn't passed, so two devices agree on what's due and on today's pick.
    The pair travels with the progress but merges on its own, not by decision 21's newest-wins,
    so a phone that picks today's verse before it has pulled can't undo a pass made elsewhere:
    the later `dailyDay` wins, and on the same day a pass wins. A write with no `dailyDay` (an
    app from before #583) leaves the stored pair alone.

---

## Shared types

```kotlin
@Serializable
data class VerseLocation(
    val bookId: Int,   // 1..66, standard canon numbering
    val chapter: Int,
    val verse: Int
)

@Serializable
data class ErrorResponse(
    val code: String,                        // e.g. "VALIDATION_ERROR", "NOT_FOUND"
    val message: String,                     // human-readable, safe to show or log
    val fieldErrors: Map<String, String>? = null
)
```

**Error codes used below:**

| Code | Status | Meaning |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Malformed body — bad email format, password too short, empty/oversized `verses`, a `bookId` outside 1..66, etc. |
| `INVALID_CREDENTIALS` | 401 | Login or account-deletion password confirmation failed — same response whether the email doesn't exist or the password is wrong (decision 4) |
| `UNAUTHORIZED` | 401 | Missing, invalid, or expired access/refresh token |
| `EMAIL_ALREADY_REGISTERED` | 409 | Registration attempted with an email already in use |
| `EMAIL_ALREADY_VERIFIED` | 409 | Asked for a verification code for an email that's already verified |
| `INVALID_CODE` | 400 | An emailed code is wrong, expired, already used or out of tries (one answer for all, decision 22) |
| `TOO_MANY_EMAILS` | 429 | This account has been sent 5 codes in the last hour (decision 23) |
| `EMAIL_UNAVAILABLE` | 503 | The server can't send email: no provider configured, or the provider refused or didn't answer |
| `NOT_FOUND` | 404 | No resource with that id — **also returned when the id belongs to another user**, so ownership is never leaked by a 403 |

---

## Auth

```kotlin
@Serializable
data class RegisterRequest(val email: String, val password: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class GoogleSignInRequest(val idToken: String)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class LogoutRequest(val refreshToken: String)

@Serializable
data class AuthResponse(
    val userId: String,
    val accessToken: String,
    val accessTokenExpiresInSeconds: Long,
    val refreshToken: String
)
```

**Emails are compared without regard to upper/lower case** (#114). Register and login trim
spaces and lower-case the email, so `Ana@example.com` and `ana@example.com` are the same account,
and the server stores and returns emails in lower case (`UserResponse.email` included). Phone
keyboards often capitalise the first letter, and Google sign-in (#112) gives emails in lower case.

### `POST /api/v1/auth/register`
Auth: none
Request: `RegisterRequest`
Success: `201 Created` → `AuthResponse`
Errors: `400 VALIDATION_ERROR`, `409 EMAIL_ALREADY_REGISTERED`

### `POST /api/v1/auth/login`
Auth: none
Request: `LoginRequest`
Success: `200 OK` → `AuthResponse`
Errors: `400 VALIDATION_ERROR`, `401 INVALID_CREDENTIALS`

### `POST /api/v1/auth/google`
Auth: none
Request: `GoogleSignInRequest`: the Google ID token the app got from Credential Manager, requested
with our **web** client ID as the server client ID (#112, decision 21)
Success: `201 Created` → `AuthResponse` for a new account; `200 OK` → `AuthResponse` when the
Google account was already linked, or has just been linked to the account with its email (which
removes that account's password and revokes its other sessions, decision 21)
Errors: `401 INVALID_GOOGLE_TOKEN` (fails any check: signature, issuer, audience, expiry,
unverified email), `409 EMAIL_LINKED_TO_OTHER_GOOGLE_ACCOUNT`, `503 GOOGLE_SIGN_IN_UNAVAILABLE`
(the server has no `GOOGLE_CLIENT_ID`, or couldn't fetch Google's keys)
Rate limited like register and login.

### `POST /api/v1/auth/refresh`
Auth: none — the refresh token itself is the credential
Request: `RefreshRequest`
Success: `200 OK` → `AuthResponse` (new access token **and** a newly-rotated refresh token; decision 2)
Errors: `401 UNAUTHORIZED` (invalid, expired, or already-rotated refresh token)

### `POST /api/v1/auth/logout`
Auth: none — the refresh token in the body is the credential, as for `refresh` (#173). The app
signs out on the phone first and has no access token left by the time it calls this.
Request: `LogoutRequest`
Success: `204 No Content` — revokes only that refresh token/session; other devices stay logged in.
The same `204` for an unknown or already-revoked token, which changes nothing.
Errors: `429` (`auth` zone)

---

## Email verification and password reset

```kotlin
@Serializable
data class VerifyEmailRequest(val code: String)   // the 6 digits from the email; spaces ignored

@Serializable
data class PasswordResetSendRequest(val email: String)

@Serializable
data class PasswordResetRequest(val email: String, val code: String, val newPassword: String)
```

Emails are compared without regard to case, as in register and login.

A rate limit that's hit answers `429` with no body: the `email` zone for endpoints that send
email, the `auth` zone for the others (decision 23).

### `POST /api/v1/auth/verify-email/send`
Auth: required
Request: none
Success: `204 No Content` — a new code was emailed to the account's address (decision 22); any
older one stops working. Sent before answering, so a `204` means the provider accepted it.
Errors: `401 UNAUTHORIZED`, `409 EMAIL_ALREADY_VERIFIED`, `429 TOO_MANY_EMAILS`,
`429` (`email` zone), `503 EMAIL_UNAVAILABLE`

### `POST /api/v1/auth/verify-email`
Auth: required
Request: `VerifyEmailRequest`
Success: `204 No Content` — the email is verified (`emailVerified` in `GET /users/me`). Also
`204` if it already was, so a second tap or another device isn't an error.
Errors: `400 INVALID_CODE`, `401 UNAUTHORIZED`, `429` (`auth` zone)

### `POST /api/v1/auth/password-reset/send`
Auth: none
Request: `PasswordResetSendRequest`
Success: `204 No Content`, **whether or not the email has an account** (decision 24). If it has
one, a reset code is emailed to it shortly after; any older one stops working. Nothing is sent
when the account has been sent 5 codes in the last hour, and the answer is still `204`.
Errors: `429` (`email` zone), `503 EMAIL_UNAVAILABLE` (no provider configured; the same for
every email)

### `POST /api/v1/auth/password-reset`
Auth: none — the emailed code is the credential
Request: `PasswordResetRequest` (`newPassword`: same rules as register)
Success: `204 No Content` — the password is changed, every refresh token for the account is
revoked, and the email is verified (decision 24). The app then signs in with the new password.
Errors: `400 VALIDATION_ERROR` (new password too short; checked before the code, so it doesn't
use up a try), `400 INVALID_CODE` (also for an email with no account), `429` (`auth` zone)

---

## Account

```kotlin
@Serializable
data class UserResponse(
    val id: String,
    val email: String,
    val createdAt: String,
    val hasPassword: Boolean,   // false for an account made with Google (#112)
    val hasGoogle: Boolean,     // Google sign-in is linked
    val emailVerified: Boolean  // the owner has proved the inbox is theirs (#155)
)

@Serializable
data class DeleteAccountRequest(val password: String? = null, val googleIdToken: String? = null)
```

`hasPassword` and `hasGoogle` tell the app how to confirm deleting the account: the password, or
signing in with Google again (#112). Older apps ignore them.

`emailVerified` is true once the owner has proved the inbox is theirs (#155): with an emailed
code, or by signing in with Google, which only gives verified emails. Accounts made or linked
with Google before this field existed count as verified; password-only accounts start
unverified. The app uses it to offer "Verify your email".

### `GET /api/v1/users/me`
Auth: required
Success: `200 OK` → `UserResponse`
Errors: `401 UNAUTHORIZED`

### `DELETE /api/v1/users/me`
Auth: required
Request: `DeleteAccountRequest` with exactly one of `password` or `googleIdToken`, a fresh Google
ID token for the Google account linked to this account (decision 5)
Success: `204 No Content` — deletes the account and cascades to all owned highlights, notes, Memorize passages and practice days, reading progress, and refresh tokens (decision 6)
Errors: `400 VALIDATION_ERROR` (neither given), `401 UNAUTHORIZED` (bad/missing token),
`401 INVALID_CREDENTIALS` (wrong password, or a Google account that isn't this account's),
`401 INVALID_GOOGLE_TOKEN`, `503 GOOGLE_SIGN_IN_UNAVAILABLE`

---

## Reading Progress

```kotlin
@Serializable
data class ReadingProgressResponse(
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val updatedAt: String
)

@Serializable
data class UpdateReadingProgressRequest(
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val readAt: String   // client's local timestamp for this read event — see decision 8
)
```

### `GET /api/v1/reading-progress`
Auth: required
Success: `200 OK` → `ReadingProgressResponse`
Errors: `401 UNAUTHORIZED`, `404 NOT_FOUND` (nothing synced yet — e.g. a brand-new account)

### `PUT /api/v1/reading-progress`
Auth: required
Request: `UpdateReadingProgressRequest`
Success: `200 OK` → `ReadingProgressResponse` — either the newly-applied position, or the
still-current one if `readAt` was stale (decision 8)
Errors: `400 VALIDATION_ERROR`, `401 UNAUTHORIZED`

*(No `DELETE`: resetting progress is just another `PUT`; there's no meaningful "no position at
all" once one exists.)*

---

## Highlights

A highlight = a set of verses (in one version) + a color. The verse list is immutable after
creation; only the color can be changed.

```kotlin
@Serializable
data class CreateHighlightRequest(
    val versionId: String,
    val verses: List<VerseLocation>,   // non-empty, see decision 17
    val color: Int                     // ARGB, same convention as UserVerse.highlightColor in the app today
)

@Serializable
data class UpdateHighlightRequest(
    val color: Int   // the only editable field — see decision 14
)

@Serializable
data class HighlightResponse(
    val id: String,
    val versionId: String,
    val verses: List<VerseLocation>,
    val color: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

@Serializable
data class HighlightListResponse(
    val highlights: List<HighlightResponse>,
    val serverTime: String             // ISO-8601, the server's clock when the list was read (decision 20)
)
```

### `GET /api/v1/highlights`
Auth: required
Query params: `bookId` (optional Int), `chapter` (optional Int, requires `bookId`), `updatedSince` (optional ISO-8601 — includes soft-deleted tombstones when present)
Success: `200 OK` → `HighlightListResponse` (active highlights only, unless `updatedSince` is set; see decision 15 for filter semantics). Pass its `serverTime` as the next `updatedSince` (decision 20)
Errors: `401 UNAUTHORIZED`

### `POST /api/v1/highlights`
Auth: required
Request: `CreateHighlightRequest`
Success: `201 Created` → `HighlightResponse`
Errors: `400 VALIDATION_ERROR`, `401 UNAUTHORIZED`

### `PATCH /api/v1/highlights/{id}`
Auth: required
Request: `UpdateHighlightRequest`
Success: `200 OK` → `HighlightResponse`
Errors: `400 VALIDATION_ERROR`, `401 UNAUTHORIZED`, `404 NOT_FOUND`

### `DELETE /api/v1/highlights/{id}`
Auth: required
Success: `204 No Content` (soft delete — sets `deletedAt`; see decision 13)
Errors: `401 UNAUTHORIZED`, `404 NOT_FOUND`

---

## Notes

A note = a set of verses (in one version) + free text. Unlike highlights, both the text and the
verse list can be edited in place (decision 14).

```kotlin
@Serializable
data class CreateNoteRequest(
    val versionId: String,
    val verses: List<VerseLocation>,   // non-empty, see decision 17
    val text: String
)

@Serializable
data class UpdateNoteRequest(
    val verses: List<VerseLocation>,   // stays within the same versionId it was created with;
    val text: String                   // to move a note to a different version, delete and recreate
)

@Serializable
data class NoteResponse(
    val id: String,
    val versionId: String,
    val verses: List<VerseLocation>,
    val text: String,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

@Serializable
data class NoteListResponse(
    val notes: List<NoteResponse>,
    val serverTime: String             // ISO-8601, the server's clock when the list was read (decision 20)
)
```

### `GET /api/v1/notes`
Auth: required
Query params: `bookId` (optional Int), `chapter` (optional Int, requires `bookId`), `updatedSince` (optional ISO-8601)
Success: `200 OK` → `NoteListResponse` (active notes only, unless `updatedSince` is set; see decision 15 for filter semantics). Pass its `serverTime` as the next `updatedSince` (decision 20)
Errors: `401 UNAUTHORIZED`

### `GET /api/v1/notes/{id}`
Auth: required
Success: `200 OK` → `NoteResponse`
Errors: `401 UNAUTHORIZED`, `404 NOT_FOUND`
*(No equivalent single-highlight GET: highlights are always acted on from the already-loaded
list in the reading view. Notes may be opened in a dedicated editor navigated to independently,
so they need a direct fetch.)*

### `POST /api/v1/notes`
Auth: required
Request: `CreateNoteRequest`
Success: `201 Created` → `NoteResponse`
Errors: `400 VALIDATION_ERROR`, `401 UNAUTHORIZED`

### `PUT /api/v1/notes/{id}`
Auth: required
Request: `UpdateNoteRequest`
Success: `200 OK` → `NoteResponse`
Errors: `400 VALIDATION_ERROR`, `401 UNAUTHORIZED`, `404 NOT_FOUND`

### `DELETE /api/v1/notes/{id}`
Auth: required
Success: `204 No Content` (soft delete)
Errors: `401 UNAUTHORIZED`, `404 NOT_FOUND`

---

## Memorize

A passage someone wants to learn by heart (#362), kept apart from highlights: one verse or up to
6 consecutive verses in one chapter, in the version it was read in, plus its practice progress.
The passage is fixed once added; only the progress changes, and only to newer progress
(decision 21). The practice games (#363) move it along.

```kotlin
@Serializable
data class MemoryProgress(
    val status: String = "NEW",        // "NEW", "LEARNING" or "MEMORIZED"
    val level: Int = 0,                // 0..5
    val nextReviewAt: String? = null,  // ISO-8601
    val lastPracticedAt: String? = null,
    val correctStreak: Int = 0,        // 0 or more
    val memorizedAt: String? = null,
    val progressAt: String? = null,    // when this progress was reached on the device (decision 21)
    val dailyDay: String? = null,      // ISO date it was last today's verse to memorize (decision 23)
    val dailyPassed: Boolean = false   // passed a game since dailyDay; merged by decision 23
)

@Serializable
data class CreateMemoryVerseRequest(
    val versionId: String,
    val bookId: Int,                   // 1..66
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,                 // verseStart..verseStart + 5
    val progress: MemoryProgress = MemoryProgress()   // a passage practiced before its first sync keeps it
)

@Serializable
data class UpdateMemoryVerseRequest(val progress: MemoryProgress)

@Serializable
data class MemoryVerseResponse(
    val id: String,
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,
    val progress: MemoryProgress,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

@Serializable
data class MemoryVerseListResponse(
    val memoryVerses: List<MemoryVerseResponse>,
    val serverTime: String             // ISO-8601, as for highlights (decision 20)
)
```

### `GET /api/v1/memory-verses`
Auth: required
Query params: `updatedSince` (optional ISO-8601 — includes soft-deleted tombstones when present)
Success: `200 OK` → `MemoryVerseListResponse` (active passages only, unless `updatedSince` is set). Pass its `serverTime` as the next `updatedSince` (decision 20)
Errors: `401 UNAUTHORIZED`

### `POST /api/v1/memory-verses`
Auth: required
Request: `CreateMemoryVerseRequest`
Success: `201 Created` → `MemoryVerseResponse`. If the account already has the same passage (same
book, chapter and verses, in any version), `200 OK` with that one instead, its progress replaced
only if the request's is newer: two phones that added it offline end up with one entry.
Errors: `400 VALIDATION_ERROR` (more than 6 verses, a bad book, status, level, timestamp or `dailyDay`), `401 UNAUTHORIZED`

### `PATCH /api/v1/memory-verses/{id}`
Auth: required
Request: `UpdateMemoryVerseRequest`
Success: `200 OK` → `MemoryVerseResponse`, with the progress the server kept (decision 21)
Errors: `400 VALIDATION_ERROR`, `401 UNAUTHORIZED`, `404 NOT_FOUND`

### `DELETE /api/v1/memory-verses/{id}`
Auth: required
Success: `204 No Content` (soft delete)
Errors: `401 UNAUTHORIZED`, `404 NOT_FOUND`

### Practice days (the Memorize streak)

The days someone passed their daily verse (#462, decision 22), as ISO dates (`"2026-12-22"`) in
the phone's own calendar. The server keeps the last 400 days per account; older ones are deleted
on the next push. Deleting the account deletes them (cascade).

```kotlin
@Serializable
data class PracticeDaysRequest(val days: List<String> = emptyList())   // at most 400

@Serializable
data class PracticeDaysResponse(val days: List<String>)   // every day kept, oldest first
```

### `GET /api/v1/practice-days`
Auth: required
Query params: `since` (optional ISO date: only days on or after it)
Success: `200 OK` → `PracticeDaysResponse`
Errors: `401 UNAUTHORIZED`

### `POST /api/v1/practice-days`
Auth: required
Request: `PracticeDaysRequest` (may be empty: then it's just a pull)
Success: `200 OK` → `PracticeDaysResponse` with every day kept, so one request both pushes and
pulls. A day already stored is ignored, so sending the same day twice is harmless; days older
than the 400-day window are dropped without an error.
Errors: `400 VALIDATION_ERROR` (not an ISO date, more than a day ahead of the server's UTC date,
or more than 400 days), `401 UNAUTHORIZED`

The Android app sends this on every sync pass after the Memorize list, with the days practiced
on the device since the last accepted push. Old app versions never call it.

---

## Bible Helper

AI answers to Bible questions from a Baptist position (#120; plan: `docs/ai_helper_plan.md`).
The server adds its own fixed instructions and asks Cloudflare Workers AI's free plan. Until
#131 only debug builds of the app call these endpoints.

```kotlin
@Serializable
data class AiMessageDto(val role: String, val content: String)   // "user" or "assistant"

@Serializable
data class AiPassage(
    val reference: String,       // USFM, within one chapter: "JHN 3", "JHN 3:16-18", "LUK 12:4,6-7"
    val text: String? = null,    // the passage in the reader's own translation, 1–2,000 characters; never a licensed version's (#383)
    val version: String? = null  // with no text: the licensed version the person reads, as the app names it ("NASB 2020")
)

@Serializable
data class AiAskRequest(
    val messages: List<AiMessageDto>,
    val language: String,
    val passage: AiPassage? = null, // only when asked with "Ask about this verse" (#132)
    val starter: String? = null     // one of the Ask tab's starter questions (#284)
)

@Serializable
data class AiAskResponse(
    val answer: String,          // verses marked as [[JHN 3:16]], [[ROM 8:28-30]] or [[PSA 23]], USFM book codes (see below)
    val crisis: Boolean,         // the person may be in danger: show the help card
    val remainingToday: Int,     // questions left today (UTC) after this one
    val promptVersion: String    // which instructions answered ("5", or "16" when topic guides were sent, #319); send it back with a report
)
```

Rules for `AiAskRequest` (any broken one is `400 VALIDATION_ERROR`, with `fieldErrors` keyed
`messages`, `language` or `passage`):
- `messages`: 1–10, oldest first, alternating, the last one from `user`. History may start with
  an `assistant` message (the app drops the oldest to fit). The only roles are `user` and
  `assistant`, so the app can never send instructions of its own.
- Sizes: each user message ≤ 1,000 characters, each assistant message ≤ 4,000, all together
  ≤ 8,000. No blank messages.
- `language`: one of the app's tags: `en`, `de`, `es`, `fr`, `pt-BR`, `id`, `fil`, `sw`, `ko`,
  `zh-Hans`. The answer comes in that language.
- `passage` (optional, #132): `reference` is a USFM code, a space and a chapter, then optionally
  `:verse`, `-verse` and `,verse` parts, all in one chapter; `text`, when sent, is not blank and at
  most 2,000 characters; `version`, when sent, is 1–20 letters, digits, spaces, dots or dashes,
  starting with a letter or digit. Its errors are keyed `passage`. The server adds it after its
  instructions as the passage the question is about, quoted, with `"""` and `[[`/`]]` in the text
  flattened so it can't close its quotes or write a marker.
  - **Without `text`** (#383): the reader's version is a licensed one, whose text may never go to
    an AI (`docs/bible-licensing.md`). The server quotes the same verses from the public-domain BSB
    it keeps for search by meaning (`search_verses`, cut at a word to 2,000 characters) and tells
    the model the person reads `version` (`ai/passage_other_version.md`), so it explains the passage
    and cites it rather than quoting the BSB as their wording. The 16 New Testament verses the BSB
    leaves out (John 5:4, Acts 8:37…, #496) are quoted from the public-domain KJV instead
    (`ai/bsb_omitted_verses.tsv`, `ai/passage_omitted_verse.md`), and the model is asked to say
    briefly why modern translations leave them out. A reference with neither is
    `400 VALIDATION_ERROR` keyed `passage`, before anything is counted; the app shows that as
    "can't answer" with no Retry, since it would be refused again. `promptVersion` is unchanged. The app sends it with each question of a conversation that
  started from the reader, so follow-ups keep it; it isn't part of `messages` or their size limits.
- `starter` (optional, #284): `saved`, `baptism`, `trinity`, `prayer`, `start_reading` or `death`,
  only with a single message and no `passage` (a new conversation's first question, from a starter
  chip). Its errors are keyed `starter`. See "Starter questions" below.

A rate limit that's hit answers `429` with no body: the `ai` zone, 5 questions a minute per
account. An account that has already had today's 15 answers isn't counted against it, so however
quickly it asks, it gets `AI_DAILY_LIMIT`, never the bare rate-limit `429` (#271).

### `POST /api/v1/ai/ask`
Auth: required
Request: `AiAskRequest`
Success: `200 OK` with `AiAskResponse`. Counts as one of the day's 15 questions.
Errors:

| Status | `code` | When | Counted |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | The rules above | No |
| 401 | `UNAUTHORIZED` | Not signed in or the token expired | No |
| 429 | `AI_DAILY_LIMIT` | This account already got 15 answers today (UTC); more at 00:00 UTC | No |
| 429 | (no body) | More than 5 questions in a minute (`ai` zone), while some of today's 15 are left | No |
| 429 | `AI_BUSY` | Cloudflare's API rate limit was reached (its error `971`, 1,200 requests per 5 minutes); try again in a few minutes (#344). Apps read any 429 that isn't `AI_DAILY_LIMIT` as "please wait a moment" | No |
| 503 | `AI_RESTING` | Cloudflare's free daily allowance is used up (its error `3036` or `4006`); back at 00:00 UTC | No |
| 503 | `AI_UNAVAILABLE` | The AI failed, took longer than 45 s, or isn't set up on this server | No |

The server asks the AI for a streamed answer even here, so it can tell a stall from a long
answer: one with no words after 12 s is given up on and asked once more (#345). The app still gets
the whole answer at once.

The instructions ask for `[[BOOK C:V]]`, `[[BOOK C:V-V]]` or a whole chapter `[[PSA 23]]` (a card,
allowed since instructions v2, #206) with the USFM code. The app also reads a whole book `[[JHN]]` (its name, no card), a space
after the number (`[[1 JHN 2:3]]`), an English name or abbreviation (`[[PHIL 4:6]]`) and a list
(`[[JHN 1:1, 14]]`) (#190). Any other marker, such as a chapter range `[[REV 13-19]]` or an
unknown book, shows as plain text; the evaluation's automatic checks flag exactly those (#207).

An answer that ran out of room ends with " …" so it doesn't look finished. If the AI returned
only the crisis marker, `answer` is empty, `crisis` is `true`, and the question isn't counted.
The daily count is taken atomically before the AI is asked and given back if no answer comes,
so questions sent at the same moment can't go past 15.

The server never logs question or answer text.

**Topic guides (#319).** With the server's `AI_TOPIC_GUIDES` setting on (off by default), a
question without a `passage` is matched by meaning to hand-checked guides
(`server/src/main/resources/ai/topics.md`): one embedding of the latest user message, counted
against search by meaning's daily cap, given up after 3 seconds. The guides it matches follow the
instructions, and the answer's `promptVersion` is `"16"`. With no match, a failure or no neurons
left, the instructions are exactly v5's and `promptVersion` is `"5"`. Nothing changes for the app.

**Starter questions (#284).** With `starter`, the server answers its own wording of that starter in
`language` (the app's `ai_starter_*` strings, kept in `StarterQuestions.kt`), never the message's
text. It keeps one answer per starter, language and `promptVersion` in `ai_starter_answers`: the
first request in a language asks the AI and stores the answer (unless it's a crisis answer, cut
off, or failed); every later one gets the stored answer straight away. Either way it **doesn't
count** as one of the day's 15 questions, works after they're used up, and `remainingToday` is
what's left of them. AI failures answer `AI_RESTING`/`AI_BUSY`/`AI_UNAVAILABLE` as usual. A new
`promptVersion` asks again; older rows are never read (at most 60 per version). With topic guides
on, a starter that matches a guide is stored and read under `"16"`, so switching the setting
never serves an answer the other instructions wrote.

### `POST /api/v1/ai/ask/stream`
Auth: required (#285)
Request: `AiAskRequest`, as for `/ai/ask`, with the same rules, limits, rate limit and starters.
Success: `200 OK` with `Content-Type: text/event-stream`: the answer as the AI writes it, as
server-sent events. Each event's `data` is one line of JSON:

| Event | `data` | When |
|---|---|---|
| `text` | `{"text": "..."}` | The next piece of the answer. Joined, they're the answer so far |
| `crisis` | `{}` | Once, when the crisis marker is seen, before the text that follows it, so the help card can show first |
| `done` | `AiAskResponse` | The end. Its `answer` is the one to show and save; the pieces were only a preview |
| `error` | `ErrorResponse` (`AI_UNAVAILABLE`, `AI_RESTING` or `AI_BUSY`) | The AI stopped partway. Not counted |

The stream ends after `done` or `error`. A stream that closes without either also means no answer.

**Ping lines (#495).** While the AI is silent, before its first piece or between pieces, the
server sends an SSE comment every 10 seconds: the line `: ping` followed by a blank line. It keeps
mobile networks from dropping a quiet connection, and lets the app tell a slow answer from a dead
one (the app gives up on a stream after 30 seconds with no data). Readers ignore every line that
isn't `event:` or `data:`, as SSE says, so older apps skip them.
The crisis marker never appears in `text`: a piece that could be its start is held back until it's
clear. Verse markers come through as written, so a piece can end inside one (`[[JHN 3:`).

Anything that goes wrong **before** the first piece (validation, sign-in, the daily limit, the
rate limit, the AI failing or resting) is the same status and JSON `ErrorResponse` as `/ai/ask`,
except that once the first ping has gone out (the AI silent for 10 s), the stream has started: an
AI failure after that is an `error` event with the same `code` (#495).
A ready starter answer is a single `done` event.

**Counting.** As with `/ai/ask`, the question is counted when it's sent and given back if no
answer comes: when the AI fails, before or during the answer, and also when the app hangs up
before `done`. Once the AI has finished, the answer counts even if `done` doesn't reach the app.

`/ai/ask` stays for app versions without streaming (1.7 and earlier); the app falls back to it on a `404` from a server
without the stream.

### `GET /api/v1/ai/usage`
Auth: required
Success: `200 OK` with:

```kotlin
@Serializable
data class AiUsageResponse(
    val remainingToday: Int, // questions left today (UTC), 0–15; counts every device of the account
    val limit: Int,          // the day's allowance, 15
    val resetsAt: String     // the next 00:00 UTC, ISO-8601: "2026-12-23T00:00:00Z"
)
```

The app shows its count before the first question of the day, and includes questions asked on
another device (#465). One indexed read of `ai_daily_usage`, no AI. Not in the `ai` rate-limit
zone, so it never uses up the 5 questions a minute, and it isn't counted. The app calls it only
when the server answered it in the last 10 minutes, at most every 5 minutes, so it never wakes a
sleeping server (Render free plan) just for the count; otherwise the app shows the last known value.
Starter questions with a ready answer (#284) don't change it.
Errors: `401 UNAUTHORIZED`

### `POST /api/v1/ai/reports`
Auth: required
Request:

```kotlin
@Serializable
data class AiReportRequest(
    val question: String,             // the question that was answered, 1–1,000 characters
    val answer: String,               // the reported answer, 1–4,000 characters
    val reason: String,               // WRONG_TEACHING, WRONG_VERSE, HARMFUL or OTHER
    val comment: String? = null,      // optional, at most 500 characters
    val language: String,             // one of the tags above
    val promptVersion: String? = null // AiAskResponse.promptVersion, at most 20 characters
)
```

Success: `204 No Content`. Stored **without the user's ID** (we need the bad answer, not who
reported it) and deleted after 90 days. Google Play's AI-Generated Content policy requires a way
to report answers (#125).
Errors: `400 VALIDATION_ERROR` (with `fieldErrors`), `401 UNAUTHORIZED`, `429` with no body (the
`ai-report` zone, 10 reports an hour per account)

---

## Search by meaning

Finds verses *about* an idea, not only verses with its words (#287). The server turns the query
into a vector with Cloudflare Workers AI (`@cf/baai/bge-m3`, the Bible Helper's account and free
neurons, ~0.01 a search) and ranks the BSB's verses by that vector and by Postgres full-text search
together (reciprocal rank fusion, k = 60), as `docs/semantic_search_eval.md` measured. When the
query is close to an entry of Nave's Topical Bible (#394), that entry's verses join the fusion as a
third list; the response is the same either way. A life situation of three or more words that
matches a topic guide ("my mother died"), and that no verse nearly says already, is ranked by
closeness to the query and to the guide's passages instead (#592): there the shared words mislead.
A verse "nearly says it" at 0.70 or closer, unless the guide is 0.15 closer still (#647).
The app's six topic tiles have their guides fixed in `ai/tile_vectors.tsv`: a search at 0.94 or closer to a
tile's gets that guide's key passages and ranking whatever its length (#647). The crisis guide still
comes first, except for a tile's own exact words. A
search in another language gets no full-text list, which only reads English (#635). Only
references come back: the app shows each verse in the reader's own translation. The query is
never stored or logged.

### `POST /api/v1/search/semantic`
Auth: none
Request:

```kotlin
@Serializable
data class SemanticSearchRequest(val q: String)   // 1–200 characters after trimming, any language
```

Success: `200 OK`

```kotlin
@Serializable
data class SemanticSearchResult(val bookId: Int, val chapter: Int, val verse: Int, val score: Double)

@Serializable
data class SemanticSearchResponse(
    val results: List<SemanticSearchResult>,   // up to 20, best first; none with `crisis` (#643)
    val keyPassages: List<String>? = null,     // #320: absent when no topic guide matches
    val crisis: Boolean? = null,               // #324: true for the crisis guide, absent otherwise
    val suggestAsk: Boolean? = null            // #401: true to offer the Bible Helper, absent otherwise
)
```

`bookId` is 1–66 as in `VerseLocation`; `score` only orders the results. `results` is empty
until the verses are loaded (`server/DEPLOY.md`), and for keys hit at random (#653, "asdfgh"), which
get nothing else either: the app says there are no results.

`keyPassages` (#320): when the query matches one of the hand-checked topic guides
(`server/src/main/resources/ai/topics.md`, the Bible Helper's), the guide's passages as USFM
references, in the guide's order: `"MAT 11:28-30"`, `"PSA 147:3"`, or a whole chapter, `"PSA 73"`.
The app shows them first, under "Key passages", in the reader's own translation; `results` may
repeat verses inside them. The query's vector is compared with the guides' phrase vectors, stored
in the server's resources (`ai/topic_vectors.tsv`, `./gradlew :server:embedTopicGuides`), by the
Bible Helper's rule (#319): a guide matches at a cosine similarity of 0.70 or more, a second one
within 0.03 of the first adds its passages too (duplicates once), and the crisis guide, when it's
at 0.70 or more and within 0.06 of the best, is shown alone. Its "Danger" phrases ("I'm not safe right
now") don't count when an "Everyday" one ("I'm worried right now") is at least 0.02 closer (#700). No extra neurons, and whatever the Bible Helper's `AI_TOPIC_GUIDES` setting. The
field is left out, not empty, when nothing matches, so apps from before #320 get the same answer
as ever.

`crisis` (#324): `true` when the guide that matched is the crisis guide (marked `Alone: yes` in
`topics.md`), whose passages are then the only key passages. The app shows the Bible Helper's help
card (a kind word and Find A Helpline) above them. Left out, never `false`, otherwise. `results` is
then always empty (#643): the verses closest to "I want to die" are about wanting to die (Job 7:15).
The app shows only the card and the passages, also when just its own phrases recognize the crisis
(its own verses of comfort then) and with a server from before #643 that still sends `results`.

`suggestAsk` (#401): `true` when the query reads like a request for help (a life situation: "my
dad is in the hospital and I'm scared") rather than a look-up, so the app offers to ask the Bible
Helper with the same words. The query's vector is closer to the nearest topic guide phrase than
to the nearest Nave's Topical Bible entry (#394); both are already computed for the search, so it
costs nothing. Never with `crisis`. Left out when the topical index or the guides aren't there,
and never `false`. The server never sends the query to the Bible Helper itself.

POST, not GET, so the query never sits in a URL or a request log.
Errors: `400 VALIDATION_ERROR` (`fieldErrors` keyed `q`), `503 SEARCH_UNAVAILABLE` (the AI_*
settings aren't set, today's free neurons or the server's 20,000 searches a day are used up, or
Workers AI failed: keep word search and say this part isn't available right now), `429` with no
body (the `search` zone, 20 searches a minute per IP)

### `POST /api/v1/search/reports`
Auth: none (a token, if sent, is ignored)
Request:

```kotlin
@Serializable
data class SearchReportRequest(
    val q: String,                         // the search, 1–200 characters after trimming
    val language: String,                  // the app's language, one of the Bible Helper's tags
    val bibleVersion: String,              // the translation's ID the results were shown in, 1–40 characters
    val appVersion: String? = null,        // the app's version name, at most 20 characters
    val results: List<String> = emptyList(),     // "Related by meaning", USFM, at most 20
    val keyPassages: List<String> = emptyList()  // "Key passages", USFM, at most 20
)
```

Success: `204 No Content`. A search whose results didn't help (#402), sent only when the person
taps Send in the sheet that shows all of the above. References are written as `keyPassages` above
(`"JHN 3:16"`, `"MAT 11:28-30"`, `"PSA 73"`): never a verse's text. Stored **without the user or
the IP** and deleted after 90 days, like the Bible Helper's reports. They become held-out queries
for `docs/semantic_search_eval_heldout.md` once someone writes the verses a good result should have.
Errors: `400 VALIDATION_ERROR` (with `fieldErrors`), `429` with no body (the `search-report` zone,
10 reports an hour per IP)

---

## ESV

The English Standard Version through Crossway's free, non-commercial ESV API (#377,
`docs/bible-licensing.md`). The server holds the API key (`ESV_API_KEY` in Render's environment,
never in the app) and asks Crossway for the app, so the key is never published and Crossway sees
the server, not the reader. No sign-in, and the app sends these without the account's token. The
server keeps no ESV text and leaves these paths out of its request log; it counts only how many
queries it made each minute (`esv_usage`, kept a day). It holds the key's limits for every reader
together: **60 a minute, 1,000 an hour, 5,000 a day**; past them it answers `429 ESV_BUSY` without
asking Crossway. Each IP also gets **20 a minute and 200 an hour** across the chapter and search
routes (the `esv` and `esv-hourly` zones). Nothing here reaches the Bible Helper or search by
meaning. Without the key, status says `available: false` and every other route answers
`503 ESV_UNAVAILABLE`; the app offers the ESV only once status says `true`.

Errors on the chapter and search routes: `400 VALIDATION_ERROR`, `429 ESV_BUSY` with `Retry-After`
(seconds; the key's limit, ours or Crossway's), `429` with no body (the per-IP zones),
`502 ESV_FAILED` (Crossway unreachable, failing, or refusing the key), `503 ESV_UNAVAILABLE`.

### `GET /api/v1/esv/status`
Auth: none

```kotlin
@Serializable
data class EsvStatusResponse(val available: Boolean)
```

The app asks at most twice a day, in the background.

### `GET /api/v1/esv/chapters/{bookId}/{chapter}`
Auth: none. `bookId` 1–66, `chapter` 1–150. One Crossway query.

```kotlin
@Serializable
data class EsvChapterResponse(val html: String) // Crossway's passage HTML, passed through
```

The chapter with headings, verse numbers and footnotes, without the reference, copyright or audio
link (the app shows the full notice and the esv.org link itself). `404 NOT_FOUND` when Crossway
has no such chapter.

### `POST /api/v1/esv/search`
Auth: none. POST so the words never land in a URL. One Crossway query a page.

```kotlin
@Serializable
data class EsvSearchRequest(val q: String, val page: Int = 1) // q: 1–100 characters (trimmed); page: 1–10

@Serializable
data class EsvSearchResult(val reference: String, val content: String) // "John 3:16", the verse's text

@Serializable
data class EsvSearchResponse(val page: Int, val totalPages: Int, val results: List<EsvSearchResult>, val totalResults: Int? = null)
```

100 results a page (Crossway's most, #636); there are more while `page < totalPages`.
`totalResults` is how many verses Crossway found on all pages, null if it didn't say (#645). The app
asks for five pages at most.

### `GET /api/v1/esv/audio/{bookId}/{chapter}`
Auth: none (#422). Where Crossway's recording of the chapter streams from: the address its audio
endpoint redirects to, read on the server without following it. The app streams the MP3 from
there and saves none of it.

```kotlin
@Serializable
data class EsvAudioResponse(val url: String) // https only
```

One Crossway query, except that the server keeps each chapter's address about ten minutes and
answers from it without a query (so a pause or a seek costs nothing). Same validation, per-IP
limits, `ESV_UNAVAILABLE`, `ESV_BUSY` and `ESV_FAILED` as a chapter; `404 NOT_FOUND` when Crossway
has no recording of it.

---

## Deliberately deferred (not in v1)

- **Change password / change email** — straightforward additions once the account exists, but no
  screen or need for them yet.
- **Multi-session management** (list active devices, revoke one remotely) — `logout` only ends
  the current device's session; there's no way yet to see or kill *other* sessions from one
  device.
- **Rate limiting on auth endpoints** — a Phase 5 (hardening) concern; doesn't change any shape
  in this document, just needs enforcing before this ships publicly.

## Open items carried over from Notes & Highlights

- Whether highlight `color` needs validation against a fixed palette vs. accepting any ARGB int.
- Whether verse locations should eventually be validated server-side against real per-version
  verse counts (decision 16) — needs the server to hold each version's `ChapterStructure`.
- Whether `GET /highlights/{id}` is needed once/if a highlight detail view is added.
- How `verses` is persisted server-side (a `jsonb` column vs. a child table) is a Phase 3 storage
  decision — it doesn't change this contract either way.
