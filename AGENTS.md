# NewTube — context for coding agents

`CLAUDE.md` only imports this file: edit here.

NewTube is a **phone-only fork of SmartTube** ("SmartTube for phones"): package
`io.github.aleixrodriala.arc` (brand-neutral so a rename never touches the
package; "arc" = the arch-"n" launcher mark), single product flavor `stmobile`,
touch UI in
`smarttubetv/src/stmobile/`, playback on **androidx.media3 1.10.1** (Cronet media
path). The TV flavors and the vendored ExoPlayer fork were deleted in the
phone-only port; pre-port history lives at the `tv-legacy` tag and the
`upstream/master` remote (that's where the original `LiveDashManifestParser`,
vendored ExoPlayer, and TV UI can still be read with `git show`).

This repository (`n3d06/newtube`) is an **independent fork** of
`aleixrodriala/newtube` and is meant to become its own app. Its display name is **uTube** (chosen 2026-12-26);
the package and signing key are not chosen yet, so code, package and APK
file names still say NewTube. Decided by the owner:
- The app stays **Java/Kotlin with Android Views**: a Rust port of the `/browse`
  parser was measured and dropped (it saved a few ms per page).
- UI options the original project declined live here and must survive merges:
  scroll-away bars, tab-name visibility. No screen or sheet shows a scrollbar.
  Content that loads shows grey blocks of its own shape that fade into it (`SkeletonView`); a white
  spinner is for what has no shape: the player buffering, sending, signing in, looking for a TV.
- Spacing: 16dp side inset on pages (12dp under the video), 20dp in sheets; list rows 16sp on pages, 15sp
  in sheets; a 24dp icon and 20dp to its label; title bars 56dp, 18sp bold; small thumbnails 8dp corners.
  "A • B • C" lines use `MetaTextView`, which breaks between the parts only.
- Icons are thin outlines (24dp grid, 1.8 round stroke, like `ic_menu_*`). A filled one means a state
  (selected tab, liked, captions on) or is a transport button.
- UI text exists in Vietnamese too: a new string in `values/` gets its
  `values-vi/` translation in the same change.
- YouTube's logo never goes into git. A machine-only launcher icon belongs in the
  git-ignored `smarttubetv/local-res/`.

Current state, open backlog, and deep context: **`docs/mobile-port/STATUS.md`**
and **`docs/mobile-port/HANDOFF.md`** (read HANDOFF before touching the player
or network stack). `docs/mobile-port/{ARCHITECTURE,ROADMAP}.md` predate the
phone-only slice — treat as historical. Settings (issue #2) have their own phone
screen in `ui/settings/`: a new setting is a row there (design and per-row audits:
`docs/settings/`), never a row in the TV `*SettingsPresenter`s, which Settings no longer opens. GTM: `docs/gtm/` is the archived July plan (its copy breaks the current rules); the live launch plan lives outside the repo.

## Repos & commit order
- Main: `origin` = github.com/n3d06/newtube, branch `main`. The original project
  is github.com/aleixrodriala/newtube; its fixes are merged on a branch of their
  own, tested, then brought into `main`.
- Submodules `MediaServiceCore` and `SharedModules` still point at
  `aleixrodriala/<name>`, which **this project cannot push to**. Do not commit in
  them: a pointer to an unpushed commit breaks every other clone. Solve it in the
  app, or fork the submodule first and change `.gitmodules`.
- The main repo never merges yuliskov/SmartTube (TV code is gone).
- Several upstream build files are CRLF: keep each file's line endings.
- The in-app updater reads this repository's releases (`update_urls.xml`). There
  are none yet, and `.github/workflows/release.yml` still expects the original
  project's certificate (`EXPECTED_CERT`): set up an own key before any release.

## Build
```
ANDROID_HOME=<sdk> ./gradlew :smarttubetv:assembleStmobileDebug   # verification builds
ANDROID_HOME=<sdk> ./gradlew :smarttubetv:assembleStmobileRelease # distribution
# -> smarttubetv/build/outputs/apk/stmobile/<type>/NewTube_<ver>_<abi>.apk
```
JDK 21. On Windows use `gradlew.bat`. Unit tests:
```
./gradlew --parallel :smarttubetv:testStmobileDebugUnitTest :common:testDebugUnitTest
```
`ReadinessGateTest` now and then fails in a full run with an SQLite
`UnsatisfiedLinkError` from Robolectric; rerun it alone before looking further.

A debuggable build runs far slower than a release one (launch ~1.3 s against
~0.45 s on a Xiaomi 13): never judge smoothness on it. For a daily build with the
debug id and key, pass `-I daily.gradle` with:
```
allprojects { plugins.withId('com.android.application') {
    androidComponents.finalizeDsl { d -> d.buildTypes.getByName('debug').debuggable = false }
} }
```
(not with unit tests: the debug-knob tests need the debuggable build). After an
`adb install -r`, `adb shell cmd package compile -m speed -f <package>` compiles
it ahead of time. Never uninstall an app that is in daily use: its sign-in and
downloads go with it.

On an x86_64 emulator add `-PemulatorAbi` (native Cronet/J2V8; without it every
CPU-bound timing runs through ARM translation — see HANDOFF §29).
Use DEBUG builds for on-device verification — the NetPath per-chunk/cronet/
request logging is debug-gated. `minifyEnabled` is off (the live-DASH parser
and pref plumbing rely on reflection over media3 internals — do not enable R8
without auditing `LiveDashManifestParser` + `Helpers.setField` call sites).

## Hard-won rules (violating these has already cost debugging days)
- **logcat dumps contain NUL bytes** — plain grep silently returns nothing;
  ALWAYS `grep -a`.
- **Always pin the adb serial** (`adb -s <serial>`) — an unpinned install once
  replaced the app on the wrong device mid-test.
- Emulator seekbar: reveal controls with a center tap; only SLOW ~800–1200 ms
  `input swipe` drags register as seeks; fast swipes do nothing; sub-300 ms
  swipes on cards register as clicks.
- **Never edit `VIDEO_INFO_TYPE_LIST`** (MediaServiceCore VideoInfoService) —
  upstream churns it constantly, and only the TV path reads it now. The phone's
  `/player` order, signed in and out, comes from `PhoneSourcePlanner`
  (`videoinfo/V2/sources/`; design and evidence: `docs/player-sources/LANES.md`),
  and its switches are static setters called from `MobileMainApplication`.
- The second `/player` call on playable videos is the **deferred WEB
  subtitle-enrichment fetch** (auto-translate lists), fires post-playback —
  it is NOT redundant; do not dedupe it.
- `GOOGLEVIDEO_RANGE_QUERY` (Media3SourceFactory) **stays false** — see
  HANDOFF for the 416/cache-poisoning post-mortem before ever revisiting.
- Edge-to-edge is **already enforced** (targetSdk 37): the
  `windowOptOutEdgeToEdgeEnforcement` attr in `styles_mobile.xml` still works on
  Android ≤15 and is ignored from Android 16 — verified by the `pfl=` window flags
  of one build on API 35 vs API 37 (`dumpsys window windows`, look for
  `EDGE_TO_EDGE_ENFORCED`). So on modern devices `setDecorFitsSystemWindows` /
  `setStatusBarColor` / `setNavigationBarColor` are **no-ops**, and what keeps
  content off the bars is `MobileActivity.installContentInsets()` plus the
  `shouldInsetContentFor*` overrides. A new screen either inherits that or
  applies the insets itself — **an overlay that paints its own scrim must opt
  out** (`MobileAppDialogActivity`), or the dim stops at the status bar.
- Single-slot caches self-evict: two shipped bugs came from a newer write
  evicting the entry the feature depended on (negative format-info cache;
  MediaSource stash cleared by its own open's reset). When adding "remember
  one thing" logic, walk the eviction timeline first.
- **A bottom sheet's surface is a THEME setting, not a `setBackground` call.**
  Material re-applies its own `MaterialShapeDrawable` to `design_bottom_sheet` on
  every layout, so code that paints that frame is silently overwritten (four files
  carried a workaround that never worked). Style `bottomSheetDialogTheme` ->
  `bottomSheetStyle` instead, and keep `elevationOverlayEnabled=false` on the theme
  overlay — the 16dp sheet elevation blends 14.75% white into `colorSurface`, which
  turned #1E1E1E into #3F3F3F.
- **Any googlevideo fetch outside the player must copy the player's two habits**
  (downloads learned both the hard way, 2026-09-11): use `MediaHttpClient` (the
  shared OkHttp client's InnerTube interceptors get a 403), and treat a media 403
  as routine — the first /player client's links are often refused; recover like
  `ErrorFixerController` (`markCurrentPlaybackRouteForbidden` + `applyNoPlaybackFix`
  + re-resolve the same itags), never by retrying the same link.
- **InnerTube must run over HTTP/2** (`protocol=h2` on every `api-http`/`player-http` NetPath
  line). The shared OkHttp client freezes its protocols when first built, so anything that builds
  it early (a `VideoInfoService.instance()` or Retrofit call at startup) used to pin HTTP/1.1
  silently; that cost a day of measurements and a 7 s `/player` stall on LTE (a NAT-dropped idle
  socket; HTTP/2's 10 s ping prevents it). The flag is now set in `MobileMainApplication`'s static
  initializer and a late call logs `prefer-http2=true IGNORED` — check that line after touching
  app startup.
- **Density is the system's, times UI scale** (since 1.10.4, issue #3). Until then
  `MotherActivity.initDpi()` swapped in one process-wide DisplayMetrics with a TV-derived
  density (2.525 on a Pixel 9, not 2.625) and `scaledDensity` equal to it, so the phone's
  font and display size were ignored in some screens and not others. Now nothing touches
  the metrics; text enlarged by the phone is trimmed a little (`MotherActivity.trimFontScale`), and
  UI scale other than 1.0x is a `densityDpi` configuration override
  (`MotherActivity.applyUiScale`). So an activity's `densityDpi`/`density` carry that
  override while `screen*Dp` stay system values: to turn a window's dp into real pixels
  use the application context's `densityDpi` (`VideoViewportCap.windowPixels`).
