# Vault Notes — project notes

Private Android notes app, modelled on how vivo Notes works (own design, not a copy). Started 2026-12-08.
Owner wants: notes locked individually with fingerprint/screen lock; a separate private folder that opens only
with its own fingerprint and stays out of file managers; normal and private notes saved separately; search in
normal notes + separate search in private notes; several themes; share as PDF / image / txt / etc.

## Toolchain (same as Orbit Office)
- Kotlin + Jetpack Compose, single `:app` module. Gradle 9.7.1 + AGP 9.5.3 (built-in Kotlin 2.3.20, only the
  compose compiler plugin applied), Compose BOM 2025.06.01, compileSdk 36, **minSdk 30** (Keystore keys that
  accept fingerprint OR device PIN with a CryptoObject need API 30). JDK 21.
- Libraries: androidx.biometric 1.1.0, fragment-ktx 1.7.1 (MainActivity is a FragmentActivity for BiometricPrompt).
  No Room/KSP: plain `SQLiteOpenHelper`.
- Release: R8 minify + shrinkResources ON (no reflection in the app), signed with the debug key, ~3 MB.
- Build (Git Bash): `./gradlew :app:assembleDebug`, tests `./gradlew :app:testDebugUnitTest` (JVM; org.json added
  as test dependency).
- Package `io.github.yashvanth1114.vaultnotes`. Git repo on GitHub: private `LoKi-1114/vault-notes`, branch `main`
  (clone it to `C:\Claude Projects\Vault Notes`; push only when the user asks). Commit after each finished step.
  This CLAUDE.md is in the repo.
- Releases for the user: same package, signed with the same debug key (cert SHA-256 c32f00fc…596d) so each APK
  installs as an UPDATE over the last one and keeps the notes. Never tell the user to uninstall. Bump versionCode.

## Architecture (app/src/main/java/io/github/yashvanth1114/vaultnotes)
- `data/Model.kt` Note (title, blocks = Text | Check items, color, pinned, folder, dates, deleted, locked), sort, search.
- `data/BlockOps.kt` pure checklist editing ops (line→item, item→text, Enter split/paste, backspace at start,
  remove). Unit-tested. `data/NoteCodec.kt` JSON for blocks + vault payload.
- `data/PublicStore.kt` `databases/notes.db` (notes + folders tables). Locked note = title in clear, content only in
  `cipher` blob. `secure_delete=ON`, no WAL (old plaintext really gone after locking).
- `data/VaultStore.kt` `no_backup/vault/vault.db`, separate DB: row = id, dates, pinned + one AES-GCM blob
  (title, blocks, colour). Vault has no folders (yet).
- `security/Crypto.kt` envelope: per-space random AES-256 DEK, wrapped by a Keystore AES-GCM key with
  auth-per-use (timeout 0, BIOMETRIC_STRONG | DEVICE_CREDENTIAL), `setInvalidatedByBiometricEnrollment(false)`.
  Wrapped DEK file `no_backup/keys/{locked,private}.key` = [1][12 iv][wrapped]. Spaces: LOCKED_NOTES, PRIVATE
  (separate keys → separate fingerprint prompts). KeyLostException → "erase and start again" dialog.
- `security/Auth.kt` BiometricPrompt with CryptoObject, suspend API.
- `share/` `TextFormats` (txt/md/html/file names, unit-tested) + `Exporter` (PDF via PdfDocument A4 with
  pagination between lines, PNG 1080 px wide split every 6000 px, FileProvider `${applicationId}.share` on
  `cache/share/`, cleared at app start).
- `ui/AppViewModel.kt` everything stateful: back stack (`Screen`), lists, vault key/decrypted notes in memory,
  EditorSession (debounced autosave 600 ms, saves on close/background), lock/unlock, move between spaces,
  auto-lock timer (Settings: immediately/30 s/1 min/5 min; sharing gets ≥120 s), `secure` → FLAG_SECURE.
- `ui/NotesScreen.kt` normal + private list (shared composable), selection mode, folders chips, TrashScreen.
  `ui/EditorScreen.kt` block editor (check items start with U+200B so backspace-at-start is detectable).
  `ui/SettingsScreen.kt`, `ui/theme/Theme.kt` (ThemeMode system/light/dark/black × 9 palettes incl. wallpaper).
- Leaving the private-notes screen locks it (key dropped). allowBackup=false + data extraction rules exclude all.

## Session 2 additions (2026-12-08)
- **Failsafe for lost Keystore keys** (`security/Recovery.kt`): optional recovery password. RSA-3072 key pair;
  `keys/recovery.pub` plain, `keys/recovery.key` = PKCS8 private key sealed with PBKDF2-SHA256 (210k) → AES-GCM.
  Every space DEK is also stored RSA-OAEP(SHA-256/MGF1-SHA-256)-wrapped in `keys/{locked,private}.rec`
  (new DEKs get a record automatically in `Crypto.complete`, no password needed). On KeyLostException with a record
  → RecoverDialog → `Recovery.recover` → `Crypto.prepareNew` + prompt → `Crypto.complete(existing = dek)`; notes never
  touched. No record → erase dialog. `suggestRecovery` dialog after a space is first created; banner in private notes;
  Settings: set / change / set new (needs fingerprints for each existing space).
- **Encrypted backup file** (`share/BackupFile.kt`, `.vnbackup`): "VNBK"+v1+passwordSeal(zip of notes.json +
  images/<id>). Export needs both keys (prompts); import skips notes with same (created, title), re-ids pictures.
- **Pictures** (`data/ImageStore.kt`): `files/images` (normal: `<id>.img`, locked: `<id>.enc`) and
  `no_backup/vault/images` (`.enc`, vault key). `Block.Image(id,w,h,sketch?)`; ids also in a plain `images` column so
  cleanup needs no key (`sweep` at app start, skips files < 10 min old). Lock/unlock/move re-stores pictures
  (`moveTo`, `load` tries `.enc` with key then plain). Gallery (PickVisualMedia), camera (TakePicture via FileProvider
  `cache/camera/`), drawing (`ui/DrawingDialog.kt`, strokes JSON in the block so it can be edited again, PNG 1080 px).
- **Formatting**: `Block.Text.spans` (`Span(start,end,Style)`: bold/italic/underline/strike/highlight/big);
  `data/SpanOps.kt` (adjust on edit via common prefix/suffix diff, toggle, covers, stylesAt) + `ListOps` (bullets
  "• ", numbering "1. ", Enter continues/ends lists). Editor draws spans with a VisualTransformation. Exports keep styles
  (PDF/PNG spans, HTML tags, Markdown **/*/~~).
- **Undo/redo** in `EditorState` (snapshots; typing bursts grouped by 1 s gaps). **Reminders** (`system/Reminders.kt`:
  exact alarm if allowed, else 5-min window; boot/update reschedule; private notes' notifications say only "Private
  note"). **Widget** (`system/NotesWidget.kt`, RemoteViews, latest 4 normal notes). **Private folders** (encrypted list in
  vault `meta` table, folder inside the payload). **Hide titles of locked notes** (title moves into the cipher payload;
  locked payload is now `{title, blocks}`; old array form still read).
- DB versions: notes.db 2, vault.db 2 (reminder, images columns; vault meta table).

## Status
Session 1 (2026-12-08): first version. Session 2 (same day): everything above; 54 JVM unit tests pass.
Session 3 (2026-12-08): **first emulator test** (Pixel_8_API_36). Emulator storage is nearly full (~400 MB free):
the 64 MB debug APK won't install, so test with the **release** build (`./gradlew :app:assembleRelease`, 3.6 MB,
same debug key) installed with `adb install -r`. That is for the emulator only, not a release for the user.
Fixed + committed: (1) one Enter in a checklist item made 2 new items (stale onValueChange from the rebuilt field;
CheckRow now ignores edits when `state.blocks[index] !== b`); (2) wrong recovery password now shown inside the
recover dialog (`vm.recoverError`), was a dimmed snackbar behind it; (3) wording: changing the screen lock is fine,
only turning it off loses keys (user asked for this behaviour; it already worked: direct PIN change and PIN→pattern
keep keys, verified).
Checked OK on the emulator: typing/autosave, undo/redo, bold+highlight, bullets (Enter continues, double Enter ends),
checklist tick/strike, Enter on empty item leaves the list, lock note with PIN, locked note in list hides content,
FLAG_SECURE on/off, private notes open/re-lock, separate searches both ways, recovery password set + wrong +
right password after PIN removal (both spaces, notes intact), PDF share (print preview correct), drawing.
Notes: new note/checklist focus the body, not the title (by design?). Undo drops keyboard focus (minor).
After recovering the locked-notes key the app returns to the list; the note needs a second tap + PIN (minor).
Saw the list screen stay black for screenshots once after a dialog was dismissed; could not reproduce.

## Session 4 (2026-12-08) — search + import, NO emulator (user banned it until they say so)
- **Search** (`data/Search.kt`, `SearchTest`): fold = lowercase, Latin/Greek/Cyrillic accents dropped (Indic marks kept),
  punctuation/brackets → spaces, emoji = own words, ZW/variation selectors/skin tones dropped. Every query word must be
  found (any order), also with spaces ignored ("helloworld", "e mail"); 4+ letter words allow typos (1, 2 for 8+, also
  as word prefix); "quoted phrase"; symbol-only query = literal. Ranked: all words in title (3) > exact (2) > typo (1),
  stable. Public search now filters in Kotlin (store.list(q="") + `searchFor`), `SearchCache` per space (keyed id +
  updated); vault cache cleared in lockVault. Cards highlight hits in title + a snippet around the first body hit;
  while searching the list is not split into pinned/others.
- **Import** (`share/TextImport.kt`, `TextImportTest`): decode = BOM → UTF-16 guess (zero bytes) → strict UTF-8 that
  also takes CESU-8 surrogate halves (suspected reason iQOO's saved .txt loses emoji elsewhere) → windows-1252.
  toNote: first short line = title (or EXTRA_SUBJECT), ☐/☑/[ ]/[x] lines → checklist items.
  MainActivity receives SEND (text/*) and SEND/SEND_MULTIPLE (text/*, image/*, octet-stream). One shared item opens in
  the editor (saved on close); several are saved straight into normal notes. Settings → "Import files" (multi-pick).
  Pictures → picture note (JPEG 90, max 2000 px).
- **Korean / Japanese / Chinese / Thai in notes** (user: e.g. a K-drama list with Korean; not app translation):
  foldLetter = NFKD per code point (Hangul → jamo so half-typed syllables match; ㄱ compat jamo → leading jamo;
  full/half-width → normal; katakana → hiragana; ゛゜ → combining). 초성 search (`Folded.initials`, query of 2+
  consonants only). Last query word ending in a final consonant also tried with it as next syllable's initial
  (불싳 → 불시ᄎ, `Query.alt`). No typo guessing for CJK/Korean/Thai/Khmer/Myanmar (`allowsTypos`). Title sort uses
  Collator. Import: legacy charsets GB18030/Big5/windows-31j/EUC-JP/949/874/1252 picked by `plausibility` score
  (common hanzi/hangul lists, Thai structure check). `AsianLanguagesTest`.
- Version 0.2.0 (code 2); APK `Downloads/VaultNotes-0.2.0.apk` (includes the languages work). All JVM tests pass.
  EMULATOR TEST 2026-12-08 (user asked): shared 5 sample notes via adb `am start -a SEND --es EXTRA_TEXT "$(cat file)"`
  (K-drama checklist ☑/☐ → checklist OK, JP/ZH/TH/emoji OK); searches OK: "hello world"→Hello(world), "grocrey cafe",
  불시착 (pasted via copy in editor; adb input text can't type Hangul), "불시착 glory". Gotcha: after emulator boot, unlock
  with PIN 1234 first or every app is "class not found" (-92). Not device-tested: .txt file/picture share, Settings import.
  Android charset names: fallbacks EUC-KR/TIS-620/Shift_JIS in case x-windows-* missing.

## Session 4b (2026-12-08) — full emulator test (user asked) + links + OLED dark, version 0.2.1
- **Links** (`data/Links.kt`, `LinksTest`): URLs, www., bare domains (TLD list), e-mails underlined in the editor
  (also in checklist items). Tapping one shows the LinkBar above the toolbar: Open / Copy / Share / Close.
- **Dark = pure black (OLED)**: the separate BLACK mode was removed; any dark theme (also Follow system) is black;
  a saved "BLACK" pref reads as DARK.
- Pinning scrolls the list to the top; trash wording for one note; short GBK Chinese .txt no longer decoded as Thai.
- Fixes from the test: share/camera temp files moved from cacheDir to `files/tmp/{share,camera}` (installd purged the
  cache WHILE the share sheet was open on the low-storage emulator; phones low on space could too); reminder dialog
  rechecks exact-alarm permission on resume and warns + links to settings when notifications are off (a dismissed
  POST_NOTIFICATIONS prompt = silent missing reminders); widget shows "🖼 Picture" for picture-only notes; restore
  dialog stays open with "Wrong password" inside.
- TESTED OK on the emulator: .txt / image / Settings import (multi), CESU-8 emoji, share as image and .txt (round
  trip back into the app), gallery + camera pictures, reminder (exact, notification, tap opens note), widget (add, tap
  opens note), backup (2 PIN prompts) + restore (wrong pw, right pw, deleted note returns, no duplicates, private
  note kept once), trash/undo/restore/empty, pin, folders, move to/from private, themes, auto-lock 30 s, all links.
- APK `Downloads/VaultNotes-0.2.1.apk` (code 3). Old 0.2.0 APK still there too. Emulator test files deleted, emulator killed.

## Session 5 (2026-12-09) — version 0.2.2 (code 4), five changes
1. **Save fix merged**: branch `fix-save-cancelled` (8942dca) fast-forwarded into main. Typing during an autosave no
   longer cancels the write ("Couldn't save: hw1 was cancelled"); only the 600 ms wait is cancellable.
2. **Cursor stays where it was** (reproduced on the emulator first). Real cause seen: the cursor DID go to the tapped
   spot, but a field that gets focus first scrolls to its OLD cursor, and `load()` had put every non-focused block's
   cursor at the end, so a long note jumped to the bottom. Also: undo/redo put the cursor at the end
   (`Int.MAX_VALUE`), and with the keyboard opening the cursor could sit hidden behind it. Fixes in `ui/EditorScreen.kt`:
   - `Modifier.tapPlacesCursor`: a tap (no drag, no long press) on a field WITHOUT focus is taken in the Initial pass,
     the cursor is set from `TextLayoutResult.getOffsetForPosition`, then focus is requested (via `focusRequest`) so
     the field's own bring-into-view goes to the right place. Focused fields handle taps themselves.
   - `load()` keeps each rebuilt block's cursor when its text is unchanged (`keptSelection`).
   - Undo/redo: `data/EditHistory.kt` (`EditHistory<S>`, `Caret(block, start, end)`, block -1 = title). Each step
     keeps caret before + after; typing groups only while within 1 s AND the cursor wasn't moved. Undo → state before +
     caret before; redo → state after + caret after. `Caret.fitTo` moves a caret off pictures. `noteCaret()` is
     called on every cursor-only move and focus gain. Title caret → `titleFocusRequest`.
   - `scrollToCaret`: a snapshotFlow on (focused block, its focus, selection, text length, viewport height) scrolls
     the editor's ScrollState so the cursor is on screen with a 48 dp margin (keyboard opening, typing, undo).
   - "Tap below the text" box kept: it is only below the last line and means "continue at the end" (normal).
   - Unit tests: `EditHistoryTest` (10). Emulator-tested: tap mid-note (no jump), tap low with keyboard closed
     (scrolls above keyboard), undo/redo (cursor + scroll to the change), checklist make/Enter (one item), tap into
     text before/after a checklist, title → body, format bar, leave app and return.
3. **Scroll bars** (`ui/Scrollbar.kt`): `ScrollbarAdapter` for ScrollState (editor) and LazyStaggeredGridState (the
   shared `NotesGrid` = normal, private and trash lists; height estimated from visible cards, exact at ends).
   `VerticalScrollbar`: shows while scrolling, fades 1.2 s after, only when content is longer than the screen; 4 dp
   bar (6 dp while dragging) in `scheme.primary`, 28 dp wide touch area around the thumb only, active only while shown.
   It sits 4 dp from the right edge: inside the editor's 20 dp padding and the grid's 12 dp gutter (covers no text or
   tick boxes). Checked in light and black dark theme.
4. **Pin mark**: `NoteCard` (ui/Components.kt) is now a Box; pinned cards get a 22 dp `primaryContainer` circle with a
   filled pin (`onPrimaryContainer`, rotated 45°) at the top-right corner; title / first body element get 18 dp end
   room. Old tiny footer pin removed. Shows in search results and private notes too. (Gotcha hit: NotePreview emits
   several children, so wrap it in a Column, never a Box.)
5. **Separate sort**: `Prefs.vaultSort` (pref key "vaultSort"); when missing it starts as `sort`, so old installs keep
   their choice for both. Private screen reads/changes only `vaultSort`; `vm.vaultNotes(sort)` is now a function taking
   the sort so the screen redraws at once (the old getter read `prefs.value` and did not recompose).
- Update check: 0.2.1 from the GitHub release installed on the emulator with notes + "sort by title", then 0.2.2 with
  `adb install -r`: update kept notes, pin and sort; private notes started in title order. No DB/manifest changes
  (notes.db 2, vault.db 2). APK `Downloads/VaultNotes-0.2.2.apk` (3.7 MB), cert same as 0.2.1. 100 JVM tests pass.
- Emulator used: Phone_API_36_Test (user allowed it for this job). Test PIN removed, app uninstalled, emulator killed.

## Session 6 (2026-12-09) — version 0.2.3 (code 5): formatting kept when text comes in or goes out
- **Shared text keeps formatting**: `share/RichText.kt` maps Android spans → `Style` (StyleSpan bold/italic,
  UnderlineSpan exact class and not composing, StrikethroughSpan, BackgroundColorSpan not white/transparent →
  highlight, RelativeSizeSpan ≥ 1.15 / AbsoluteSizeSpan large → big; URLSpan ignored). `RichText.incoming(EXTRA_TEXT,
  EXTRA_HTML_TEXT)`: spans of the CharSequence first, else HTML (Html.fromHtml) put onto the plain text with
  `SpanOps.alignTo` (same characters apart from whitespace, else ignored). `TextImport.toNote(..., spans)` keeps spans
  through CRLF normalising, trimming, title line and checklist splitting (title and checklist items stay plain).
  Only for text shares; .txt files and pictures have no styling. Picture captions still plain.
- **Copy/paste keeps formatting** (`ui/EditorScreen.kt` `StyledClipboard`, provided as `LocalClipboard` around the
  editor Scaffold; Compose 1.8 text fields use `Clipboard`, not ClipboardManager): copy from a text block with styles
  → `ClipData.newHtmlText(spanned, html)` (other apps get it too); paste: `getClipEntry` notes the clip's styles in
  `state.pasted`, `onTextChanged` finds the piece with `SpanOps.insertedAt` and applies its spans instead of the
  typing styles. Checklist items and the title stay plain.
- Tests: `RichImportTest` (6); 106 JVM tests pass. NOT tested on a device/emulator (user didn't OK the emulator).
- Repo made PUBLIC this session at the user's request; local clone and APKs deleted afterwards (clone again to work).

## Session 7 (2026-12-10) — version 0.2.4 (code 6): find in note, sturdier formatting import, formatting check
User asked: search inside a note (locked notes don't show in the list search), "text attributes still don't
transfer" (from iQOO Notes), and make sure the backup keeps formatting.
- **Find in note** (`data/FindInNote.kt`, same forgiving matching as list search via `Search.highlights`): 🔍 in the
  editor's top bar swaps it for a find bar (field, n/m, up/down, back/Back closes). Hits marked in title
  (`FindTransformation`), text blocks (`SpanTransformation` + `FindMarks`) and checklist items (shifted +1 for ZW);
  current hit stronger (tertiary), scrolled to (top third). Starts at the first hit after the cursor.
- **Formatting in**: `share/HtmlStyles.normalize` turns CSS (font-weight ≥600/bold, font-style italic, text-decoration
  underline/line-through, background(-color) not white/transparent incl. rgb()/rgba()/#rgb/names, font-size ≥115%,
  <mark>/<strong>/<em>/<ins>/<del>) into tags Html.fromHtml knows. `SpanOps.alignLoose` (in-order match with resync,
  ≥60% of non-space chars) instead of all-or-nothing alignment. Share also reads the intent's ClipData item.
  Keyboard clipboard-bar pastes (plain commitText): `ClipWatcher` reads the clip only when it says HTML/styled
  (no "pasted from clipboard" toast for plain clips), once per clip timestamp; insertion ≥8 chars (or with \n) that
  equals the clip text gets its styles.
- **Formatting check** (Settings): report (saved in files/format-report.txt, no note words) of the last share/paste: sender package, action/type, extras
  keys, span classes, HTML tags + formatting CSS (no words), ClipData, files, result. "Copy report" button.
  PURPOSE: we don't know what iQOO Notes sends. Notes say it shares as .txt and image = no formatting possible.
- **Backup**: already kept everything (spans, checklist ticks, colour, pin, folder, reminder, drawings, locked,
  private). Now proven by `BackupKeepsFormattingTest`. 118 JVM tests pass.
- EMULATOR-TESTED (user allowed): CSS share (bold/underline/rgb highlight) kept, find bar (3 hits, next, "hello world"→Hello(world)), report survives app close (fix: was in memory only). APK `Downloads/VaultNotes-0.2.4.apk`, cert c32f00fc…596d.
  `local.properties` (sdk.dir) recreated after the clone (git-ignored).

## Session 8 (2026-12-10) — version 0.2.5 (code 7): search ranks the typed phrase first, jump to the match
User asked: searching "driver for tomorrow" must put the note with those words together first (not notes with
"river" or "for t"), and tapping a result must scroll to the match and highlight it for a moment.
- **Ranking** (`Search.rank`, `Search.tier`, `Query.sequence` = words as typed, repeats kept): 0 none, 2 typo,
  exact 4..9: 8-9 words together as typed starting at a word start (or with spaces ignored), 6-7 all words in typed
  order, 4-5 all words somewhere; +1 when that tier is reached in the title alone. Last word's Korean alt counted.
- **Jump**: `EditorSession.jumpTo` = list/private query when a note is opened from search (also locked notes after
  unlock). `FindInNote.best` = words together (`Search.together`) > first hit in the first block with all words >
  first hit. Editor `LaunchedEffect(session)` waits up to 60 frames for layout, scrolls (shared `showHit`, a third from
  the top), flashes the range (tertiary 45 % alpha, 1.8 s, then fades 0.9 s); typing in that block ends it at once.
- `SearchOrderTest` (6); 124 JVM tests pass. NOT emulator-tested (no OK asked; user wanted push + clean-up at once).
- Signing key: the user asked to MOVE `~/.android/debug.keystore` to `C:\Claude Projects\Vault Notes\` (that folder
  now holds only the key). To build again: clone the repo elsewhere or into that folder, and copy the keystore back to
  `~/.android/debug.keystore` (or point signingConfigs.debug at it) before building, or updates won't install.

## Session 9 (2026-12-13) — version 0.2.6 (code 8): whole-phrase search first, number-aware title sort
Problem in 0.2.5: searching a code like "ABC-482" listed longer codes ("ABC-4823") first.
Cause: tier 4 ("together as typed") also matched when the last word was only the START of a longer word, so
"ABC-4823"/"ABC-4820" tied with "ABC-482" and the list's own sort order decided.
- Search.tier now has tier 5 = the query as a whole piece (`Search.wholePiece`: word start + word end, spaces/punct
  between letters optional, so "ABC-482", "ABC 482", "ABC482" all count; "ABC-4823" doesn't). Rank is now 4..11
  (10-11 whole piece). Everything else is still listed below, as before.
- FindInNote.best / Search.together(wholeOnly): tapping a result jumps to the whole match before a longer one.
- Title sort: `NaturalOrder` comparator in Model.kt (digit runs by value, text by Collator) → Note 1, 2, 3 … 10.
  Used by sortedFor(TITLE), so both normal and private notes get it.
- Tests: WholeMatchAndTitleSortTest (130 tests pass). Release APK in Downloads as VaultNotes-0.2.6.apk: same
  package + same signing cert (c32f00fc…) as 0.2.5, no database change → installs over 0.2.5, notes kept.
  NOT emulator-tested. Pushed + GitHub release v0.2.6 with the APK (checksum verified); local clone, Downloads APK
  and the ~/.android key copy deleted at the user's request (key only in C:\Claude Projects\Vault Notes).
- Build setup after a fresh clone: local.properties with sdk.dir (git-ignored) and copy
  C:\Claude Projects\Vault Notes\debug.keystore to ~/.android/debug.keystore (delete that copy again when done).

## Session 10 (2026-12-14) — version 0.2.7 (code 9): list keeps its scroll, find bar opens from search
User asked: going back from a note jumped the list to the top; search card previews showed the first single word
("You" in "Lost You Forever", "My" in "Mydramalist") instead of the searched phrase; when a note matches in several
places, open it with a PDF/Word-style n/m bar with arrows, closest match first.
- **Scroll kept**: `ListPosition` (LazyStaggeredGridState + last query) lives in the view model (`listPosition`,
  `vaultListPosition`), passed to `NotesGrid`. The "search changed → scroll to top" effect now fires only when the
  query really changed (it used to fire again on return with the same query).
- **Ranked hits** (`Search.rankedHits`, `HIT_WHOLE 4 > HIT_TOGETHER 3 > HIT_WORD 2 > HIT_PART 1`): the query as typed
  is ONE hit (its words are not counted again), then whole words, then parts of words / typos; best first, then
  reading order. `Search.snippet` centres on the top hit. Cards show "N matches" when > 1.
- **Find from search**: `FindInNote.find` returns hits sorted by closeness (then title, block, position); `startAt`
  only looks among the closest group. Opening a note from search now opens the find bar filled with the query
  (no keyboard: `findQuietly`, `keepFindAt` flags), at `FindInNote.best`; the old 1.8 s flash was removed.
- Tests: `RankedFindTest` (3); SearchTest snippet now expects the phrase as one range. 133 JVM tests pass.
  NOT emulator-tested. APK signed c32f00fc…596d. Pushed + GitHub release v0.2.7; local clone deleted (user asked).

## Session 11 (2026-12-14) — version 0.2.8 (code 10): search no longer lags (cloud session, not built into an APK)
User: typing in the search bar lagged ~0.5 s with long notes (no length limit in this app). Phone-wide stutter turned
out to be the phone (fine with the app closed).
- Cause: every visible `NoteCard` ran `Search.snippet` + two `rankedHits` on the MAIN thread for every letter; each
  folded the note's whole text again (fold is NFKD per code point). Private search (`vaultNotes()`) sorted + searched
  every private note during composition. `refresh()` also redrew the home-screen widget on every search letter.
- Fix: `Search.cardMatch(q, haystack, locked)` → `CardMatch(title marks, snippet, count)` using the folded text already
  cached in `SearchCache` (`rankedHits`/`highlights` take an optional `Folded`). Public: worked out in `refresh()` on IO
  → `vm.noteMatches`. Private: `NotesScreen` `produceState` on Dispatchers.Default (150 ms debounce while searching)
  calling `vm.vaultView(all, sort, folder, query)`; first frame worked out at once without search (no "No notes" flash);
  `vaultView` clears the vault search cache if the vault was locked meanwhile. Cards take `searching` + `match`, never scan text.
  `rankedHits` overlap check now a TreeMap (was O(n²) with thousands of hits). Widget only redraws when notes change
  (`refresh(widget = false)` for search/folder). Card previews lay out at most 1500 chars per block. Title sort builds
  each key once.
- `SearchSpeedTest` (3): cards identical to the old code for 16 queries (Korean, typos, literal, phrase, locked); title
  sort unchanged; 500k-char note: old card 130-150 ms on the screen thread (server CPU; a phone is slower), now 0 ms there.
  136 JVM tests pass. NOT device/emulator-tested. Built in a Claude Code cloud session (no signing key there): the APK
  must be built on the PC with the debug keystore from C:\Claude Projects\Vault Notes (see Session 9), else it won't
  install as an update.

## Session 12 (2026-12-15) — version 0.2.9 (code 11): 0.2.8 finished, built on the PC, measured on the emulator
User asked again for instant search typing (same list as Session 11) + real timings. Session 11's work was checked and kept;
changed on top of it:
- **Private search is a view-model job** like `refresh()` (was a `produceState` in NotesScreen): `refreshVault(wait)`
  works out `vaultList` (`ListView(notes, matches, query)`) on Dispatchers.Default; `searchPrivate` waits 150 ms. Any
  change of `vaultAll` / `vaultFolder` (custom setters), `vaultSort` (updatePrefs) re-runs it. `enterVault` works out the
  first view before the screen shows (no "No notes" flash); `lockVault` cancels the job and empties `vaultList`.
- **`ui/SearchTrace.kt`**: timing log, OFF unless `adb shell setprop log.tag.VNSearchTime DEBUG` + app restart; logs only
  times/lengths. Key time = KeyEvent eventTime (MainActivity.dispatchKeyEvent), field/results = frame commit
  (`registerFrameCommitCallback`); `vm.notesQuery` / `vaultList.query` = the search a list was worked out for.
  GOTCHA: with Gboard active, `adb input text` letters arrive as IME commits (no key time → "key→change 0.0"): switch to
  the voice IME (`ime set com.google.android.tts/...VoiceInputMethodService`, `ime disable` Gboard); the system turns
  Gboard back on after a PIN prompt / install, so set it before every run.
- Test notes: 25 .txt (one 500,000 chars) pushed to /sdcard/Download, media-scanned, shared in one by one with
  `am start -a SEND -t text/plain --grant-read-uri-permission -d content://media/external/file/ID --eu
  android.intent.extra.STREAM <same>` (EXTRA_TEXT can't carry 500k chars). Emulator Phone_API_36_Test, PIN 1234.
- MEASURED (emulator, 25 notes incl. 500k chars, "driver tomorrow" typed 0.7 s/letter, then deletes + "market" burst),
  key → letter shown in the field / key → results shown, median (worst):
  normal 0.2.7: field 188 (605) ms, results 547 (1300) ms; delete/burst field worst 3503 ms.
  normal 0.2.9: field 16 (23) ms, results 196 (458) ms; delete/burst field worst 27 ms.
  private 0.2.7: field 248 (964) ms, results 276 (964) ms; delete/burst worst 2145 ms.
  private 0.2.9: field 16 (26) ms, results 185 (538) ms; delete/burst field worst 35 ms.
  Results ≈ 150 ms wait + work. Notes found per letter identical before/after (25,19,19,22,…,18).
- Update test: 0.2.7 (code 9) with 25 private notes → `adb install -r` 0.2.9: all 25 private notes there, same PIN.
  136 JVM tests pass. APK `Downloads/VaultNotes-0.2.9.apk`, cert c32f00fc…596d. Pushed + GitHub release v0.2.9 with the APK (checksum verified).
  Emulator cleaned (Gboard back, PIN cleared, app uninstalled, test files deleted, killed).

## Session 13 (2026-12-31) — version 0.3.0 (code 12): links between notes, random picker, scroll kept after a search
- **Links**: `Span(style = LINK, ref = NoteRef)`; `NoteRef` = id + created (+ line hash / nth mention or TOP), numbers only,
  so an unprotected note never holds words of a protected one. Also in `Block.Check.links`. Resolved by id+created, else
  created (survives restore / moving). `data/NoteLinks.kt` match (exact title > in title > in text; duplicates = Ask; no
  typo guesses), places, locate. `data/NameLists.kt` finds the "1. " / "• " / checklist lists. UI: link button in the editor
  toolbar, `ui/LinkDialogs.kt`; tap = `tapPlacesCursor` → `vm.openLink`; Back = `vm.trail` (keeps scroll). Links only work
  inside one space (normal or private). Copy/paste keeps them (Annotation span); exports drop them.
- **Random picker**: `Block.Wheel(items)`, null = follows the nearest list above, live. `ui/WheelDialog.kt`, `data/WheelMath.kt`.
  In the editor's + menu (was the picture button). `Block.isMedia` = picture or wheel (no text).
- **Search scroll**: `ListPosition.searchGrid` for results, `grid` for the whole list; Back clears the search first.
- **Signing**: `local.properties` needs `vaultnotes.keystore=D\:\\Claude Projects\\Vault Notes\\debug.keystore`; the key in
  `~/.android` now belongs to other apps, leave it alone. The local clone was deleted after 0.3.3 (user's request): clone into
  `D:\Claude Projects\Vault Notes\vault-notes`, set the noreply e-mail, and write `local.properties` again (`sdk.dir` + the line above).
- 154 JVM tests pass; emulator-tested (auto + manual links, duplicates, deleted target, locked target with PIN, wheel, search
  scroll, update install). NOT tested: links inside private notes on a device.
- **0.3.1**: link menu names the list by its heading; without a cursor in a list "Choose lists to link…" (`listChoices()`).
- **0.3.2, long notes and search faster**: `data/TextParts.kt`: texts over 12,000 characters are EDITED as several fields of
  ~8,000 (cut at line breaks), because a field redraws all its text per letter. `state.model()` = parts (indexes of
  `state.blocks`), `state.saved()` = what is saved, `state.whole()/change()` for every `BlockOps` call. Later parts start with
  ZW like checklist fields (`UiBlock.pre`). Trade-off: a text selection can't cross from one part to the next.
  `Links.find` only looks at words with a dot; `rankedHits` uses a Matcher (Regex.findAll copied the text per hit);
  `sortedNotes` keeps the read list between letters (`refresh(widget = true)` drops it); search waits 80 ms (was 150).
  Emulator, same notes, 0.3.1 → 0.3.2: typing in 100k characters p50 101 → 17 ms, late frames 77% → 10%; 20k 32 → 17 ms;
  CPU for one search 1.8-2.6 s → 0.8-1.0 s, same matches. 164 JVM tests pass (`LongNoteTest`).
- **0.3.3, "Copy all text"** in the editor's More menu (`copyAll`, `TextFormats.styled`): title + text with styles and links,
  marked sensitive for private / locked notes. The EMULATOR shares its clipboard with the PC and turns every clip into plain
  text within milliseconds, so styles and links can't be pasted there; read back right after copying they were all there.

## Session 14 (2026-12-31) — version 0.4.0 (code 16): filter by lists, picker for large lists
- **Filter by lists** (More menu, or the icon in the empty find bar): `data/ListFilter.kt` + `ui/FilterSheet.kt`. List titles are
  categories (`NameLists.heading`; a note that is one untitled list uses the note's title). Lists of other notes in the same
  space are offered when they share a name with this note; same title = merged. A short name counts as the longer one only
  if exactly one longer name has it ("Bumrah"). Match all / Match any. Every place of a name is marked, but the counter and arrows take each name once
  (`stops`, the user's choice). Hits go through the find bar's marks and arrows
  (`filterOn`); `EditorSession.filter` keeps it while a linked note is open.
- **Random picker**: with a filter on it asks list or filter results (`PickFromDialog`, `wheelFilter`). Over 20 names, or one
  over 30 characters: a reel (`Reel`, `WheelMath.strip`) instead of the wheel.
- **Links**: nothing is linked before the user has checked it (`ReviewLinksDialog`: unsure names on top, tap a row to choose by
  hand). Other word order and same-sounding spellings link by themselves (`NameSounds`: "Kholi Virat" = "Virat Kohli"); typos,
  initials and half names are only suggested (`Match.Guess`), as Mandeep / Sandeep Singh are one letter apart. A name that is
  only an entry of another note's list doesn't count as a match (`telling`).
- **Picker**: "Don't pick the same name twice" = `Block.Wheel.once` + `picked` (saved in the note, "Start over" clears it).
- 178 JVM tests pass; emulator-tested. NOT tested on a device: the filter and the link review in private notes.

## Session 15 (2027-01-01) — version 0.4.1 (code 17): exclude lists in the filter
- User's example: men in their 30s, but no Indians. `ListFilter.Choice.excluded`; section "Exclude" in `FilterSheet`, shown once a
  list is ticked. `excludable()` offers only lists that share names with the result, with how many each takes away ("Indian (−2)").
  Works with Match all / any and lists of other notes; label "Men + 30s, not Indian"; marks, arrows and picker follow.
- 180 JVM tests pass; emulator-tested (update over 0.4.0, exclude, let back in, clear, other note's list, picker's choice).
  NOT tested on a device: the filter in private notes.

## Session 16 (2027-01-01) — version 0.5.0 (code 18): names and words open web pages, in a chosen browser / private window
- **Names → web page**: `Note.site` (link menu → "Web page for all names…"; DB v3 column `site`, null for locked notes, where it is
  in the encrypted payload). `data/WebNames.kt` finds list entries, "Virat-kohli/ Jasprit-Bumrah/ Glenn-Maxwell(Aus)", Hyphen-Names
  and codes; looked up line by line with a cache (12,000 characters: ~1 ms per letter on the PC), cleared when private / locked notes
  close. "kohli" → "Virat Kohli" only if exactly one longer name has it (own part between rulers first).
- `data/WebSites.kt`: known sites (Wikipedia goes straight to the page), {name} patterns, learned from the page of one name, else a
  DuckDuckGo search inside the site. Addresses with a number of their own ("virat-kohli-253802") can't be learned.
- **Single words**: `Span(LINK, web = address or full name)`. A tap shows the LinkBar like a written URL (`EditorState.linkAt`); only
  links to notes (`ref`) open at once.
- **Browser**: Settings → Web links (`system/WebOpen.kt`, `ui/WebDialogs.kt`). Chromium browsers refuse incognito tabs from other apps
  (`IntentHandler.isAllowedIncognitoIntent`) but take a one-time private page (ephemeral custom tab; Brave 1.104 declares it). Firefox:
  extra `private_browsing_mode`. If private isn't possible nothing is opened.
- **Names → their part of a note**: `Note.sections` (same dialog, `SiteDialog`), `data/Sections.kt`: parts between rulers, the first line
  is the name; note titles count too. Index of the other notes in the space, built when the note opens (1.35 million characters: ~0.1 s
  on the PC). Only names with a target are underlined, unless a web page is set as well; several targets = `ChooseNoteDialog`. "Link all
  names" (`NoteLinks.Matcher`) prefers a part over a mention. With a web page set, hand-made note links show the bar too.
- **Delete text in all notes** (list menu, normal and private apart): `data/TextWipe.kt`, `ui/WipeScreen.kt`, `vm.wipeText/undoWipe`. Exact
  text, every place ticked and shown first; Undo until the screen is left; locked notes after "Include"; edit dates stay.
- Dialogs with a text field that are tall need `Modifier.imePadding()` + `decorFitsSystemWindows = false`, or the keyboard hides Save.
- 203 JVM tests pass. Emulator-tested: update from 0.4.1 (notes kept), 12,400-character note, sections, web page in private Brave (x86
  build; secure window, empty history, Back returns), Chrome 133 refused, one linked word, delete + undo + untick, locked and private
  notes. The arm64 Brave shows "Aw, Snap" on the x86 emulator only because it is translated there: look at it on the phone. NOT tested:
  Firefox. Typing in that note with 220 names on: ~30 ms a frame instead of ~21 on the emulator.

## Session 17 (2027-01-01) — version 0.5.1 (code 19): names with a remark
- "Virat Kohli (Cricketer)" = "Virat Kohli" for the picker's "Don't pick the same name twice" (`WheelMath.left`). `NameLists.shortName`
  also cuts at "[", "{", " -", " = ", " / " and " | " (filter, links, parts). Picker and filter show names as before. JVM tests only.

## Session 18 (2027-01-02) — version 0.5.2 (code 20): private links in Brave, Enter in lists
- **Brave opened private links normally** (reproduced): Brave's switch "Open external links in Brave" (Settings → Brave Shields &
  privacy) off = it drops every custom tab request (`BraveLaunchIntentDispatcher.isCustomTabIntent`); apps can't read or get around it.
  `WebOpen.cameAsAsked` looks afterwards whether the page lies in our own task; if not, `Prefs.privateRefused` + `NotPrivateDialog`, and
  the next private link waits for "Try again". The browser dialog names the switch.
- **Enter in lists** (reproduced with fast typing: lost first letter, lost number): "2. " was added in onValueChange, so a letter that
  came before the next frame overwrote it, and Compose restarted the keyboard. Now `ui/ListKeyboard.kt` (`InterceptPlatformTextInput`)
  commits "\n2. " itself (`ListOps.enterStep`); `afterEnter` is only left for real Enter keys. It also reports capitals after "• " and in
  checklists. Never change a field's text in onValueChange if it can be done there.
- **Checklist**: Enter closed and reopened the keyboard, as every field was rebuilt. The new item takes over the focused field
  (`EditorState.keepField`). Ending a checklist (Enter on an empty item) still does that.
- All JVM tests pass; emulator-tested with Gboard (numbers, bullets, checklist, 250 and 320 lines) and Brave Nightly x64 (switch on, off,
  on). Typing by `input tap` on Gboard's keys; `input text` bypasses the keyboard. NOT tested on a phone.

## Pick up here
00000000000000000. 0.5.2 is on GitHub release v0.5.2. Ask: was the switch off in the phone's Brave, do lists and checklists type well now? Then the 0.5.0 points below.
0000000000000000. 0.5.1 is on GitHub release v0.5.1 (local clone deleted again, user's request). Ask about it together with the 0.5.0 points below.
000000000000000. 0.5.0 is on GitHub release v0.5.0; the local clone was deleted again (user's request, see Session 13 for setting it up). Ask how it goes on the phone: private page in the phone's own Brave, names opening their part of a note, "Delete text in all notes", typing in long notes with names on. Firefox is untested.
00000000000000. 0.4.1 is on GitHub release v0.4.1 (local clone deleted again, user's request). Ask how Exclude feels on the phone,
    and about the 0.4.0 points below.
0000000000000. 0.4.0 is on GitHub release v0.4.0; the local clone was deleted again (user's request, see Session 13 for setting it up).
    Ask how it goes on the phone: filter by lists, link review, picker without repeats, all of it in private notes too.
000000000000. 0.3.3 is on GitHub release v0.3.3; the user updates the phone from there. Ask how it goes on the phone: linked
    names, random picker, typing in long notes, "Copy all text" (do links survive a paste there?), links in private notes.
00000000000. Give the user 0.2.9 (Downloads/VaultNotes-0.2.9.apk); ask whether search typing feels instant on the phone.
    APK also on GitHub release v0.2.9.
0000000000. (done in Session 12: 0.2.8 work shipped as 0.2.9)
000000000. Ask how 0.2.7 feels: list stays in place after Back, search preview shows the phrase, find bar n/m from search.
00000000. Ask how 0.2.6 feels on the phone: "ABC-482" first, title sort Note 1, 2 … 10. APK on GitHub release v0.2.6.
0000000. Ask how 0.2.5 search feels on the phone (order of results, jump + flash). APK on GitHub release v0.2.5.
000000. Give the user 0.2.4. Ask them to share a formatted note from iQOO Notes (and copy/paste one), then send the
     Settings → Formatting check report. If it says plain / .txt / image, iQOO sends no formatting: say so plainly.
     If it lists unknown span classes or CSS, map them in RichText/HtmlStyles. 0.2.4 is pushed and on GitHub
     release v0.2.4 (APK attached); local clone + APK were deleted at the user's request: clone again to work.
00000. 0.2.3 is on the GitHub release v0.2.3 (installs over 0.2.1/0.2.2, keeps notes). Ask the user whether sharing
     from iQOO Notes now keeps bold/underline/highlight (only works if iQOO sends styled text or HTML; if it doesn't,
     nothing can be done for shares) and whether copy/paste inside the app keeps formatting.
0000. Ask how the 0.2.2 changes feel: cursor, scroll bars, pin mark, separate private sort.
000. Give the user VaultNotes-0.2.1.apk (install over the old one, notes kept). Ask how it goes on the phone.
00. Ask the user how 0.2.0 went on the phone: share from iQOO Notes (text, .txt, image), emoji kept?, search
    (brackets, typos, highlights, Korean K-drama list). If saved .txt emoji are still wrong, get a sample file and look at the bytes.
0. Session 3b (2026-12-08, commit "New notes start in the title..."): fixed title focus on new notes (tested OK),
   undo keeps focus (tested: typing after undo goes into the note, but result showed "body
X" - check undo of a
   typing burst once more), locked note opens right after recovery (openAfterRecovery; TESTED OK 2026-12-08, recipe:
   `locksettings clear --old 1234`, set-pin, open locked note, recover). APK in Downloads replaced with this build.
   USER TEST 2026-12-08: iQOO Notes SHARE as text keeps all emojis (WhatsApp OK), but its SAVED .txt file shows only
   2 emojis in Chrome/Word/HTML viewer -> saved file likely in a legacy charset that drops emojis. So share-receive
   (ACTION_SEND text) is the main import path; .txt file import is secondary (detect charset: BOM/UTF-8 validity,
   fall back). Ask which 2 emojis survived + ask for a sample saved .txt in Downloads to inspect bytes.
   NEXT (user asked): import notes from the phone's default notes app (user's phone notes app, probably vivo Notes)
   incl. EMOJIS. Plan: receive ACTION_SEND/SEND_MULTIPLE text/plain + text files (share from the notes app ->
   Vault Notes), plus "Import .txt files" in Settings (SAF multi-pick); first line = title. USER ANSWERED: iQOO (vivo) default Notes app, it shares notes as .txt and as image. Do not ask again:
   build share-receive for text/plain + .txt files (and maybe images as a picture note). Emojis: check typing, PDF/PNG export and search with emoji (surrogate pairs in
   SpanOps/BlockOps offsets).
1. Emulator test list is DONE (Session 4b). PIN is 1234. Ask before using the emulator again (memory "no-emulator-until-told").
2. Not built: handwriting recognition, voice notes, tags, cloud sync (would conflict with "notes stay on the phone").
