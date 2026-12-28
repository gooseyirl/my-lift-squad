# Build and store pipelines

Every app repo has the same GitHub Actions workflows and scripts. Only
`.github/app.env` (names, IDs, demo scenes, categories) and the app's own
demo scenes differ, plus optional `app_*.sh` hooks. When a workflow is
improved, copy it to every repo unchanged.

## Android (`android/`)

| Workflow | When | What |
|---|---|---|
| Android build check | every push / PR | unsigned R8 bundle + unit tests (+ `app_build_checks.sh`) |
| Test APK | push to main or `claude/**` | installable "Test build" pre-release, `<package>.test` |
| Screenshots | push to `claude/**` | every demo scene (`ANDROID_SCENES`) as `SHOT` log lines |
| Release launch check | push / by hand | R8 build on an emulator, optional upgrade from an older tag (+ `app_launch_steps.sh`) |
| Release to Google Play | by hand / `v*` tag | signed AAB, optional upload to a track |
| Promote to production | by hand | moves a tested build to production, no rebuild |
| Store screenshots | by hand / scene changes | Play phone screenshots (`ANDROID_STORE_SHOTS`), committed to `android/play/screenshots/phone/` |
| Update Play store listing | push checks, by hand uploads | text, icon, feature graphic, screenshots from `android/play/` |
| Pull store listings | by hand | copies the live Play (and App Store) listing into the repo |

## iOS (`ios/`)

| Workflow | When | What |
|---|---|---|
| iOS build check | every push / PR | unit tests, Release device build (+ `app_ios_checks.sh`), `IOS_SCENES` as `SHOT` lines |
| iOS App Store screenshots | by hand / scene changes | 6.9" iPhone (and 13" iPad) sets, committed to `ios/screenshots/` |
| iOS App Store upload | by hand | archive, sign, upload; build number = run number |
| iOS App Store listing | by hand | text from `ios/app-store/`, screenshots, categories, age rating |
| iOS review demo video | by hand / `v*` tags | App Review (Guideline 2.1) video: `ReviewDemoUITests` on the newest iPhone Pro Max, from the Home Screen; checks H.264, 20 to 35 s, under 100 MB; `review-demo` artifact with `ios/app-review-notes.txt` |

## Demo scenes

Debug builds open straight on a screen with fixed content, for screenshots:
Android with `am start ... --es demo <scene>` (or an `open_scene` function in
`.github/scripts/app_scene.sh`), iOS with the launch argument
`$IOS_DEMO_ARG <scene>`. Release builds ignore both.

## App Review demo video (iOS)

Each iOS app has a UI test target with `ReviewDemoUITests` (its own
`ReviewDemo` scheme, set by `IOS_REVIEW_DEMO_SCHEME` if named otherwise) that
presses Home, taps the app icon and plays through the core screens and
Settings. `bash .github/scripts/record_ios_review_demo.sh` records it locally
to `ios/review-demo.mp4` (gitignored); the optional
`.github/scripts/app_review_demo.sh` hook seeds defaults so every run is the
same. `ios/app-review-notes.txt` answers Apple's standard review questions
(purpose, access, external services, regions, regulated content, purchases)
for App Review Information > Notes.

## Secrets (per repo)

- Android: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
  `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `PLAY_SERVICE_ACCOUNT_JSON`
  (see `PLAY_RELEASE_SETUP.md`)
- iOS: `APPSTORE_KEY_ID`, `APPSTORE_ISSUER_ID`, `APPSTORE_KEY_P8` (App Store
  Connect API key, Admin role)

## Usual release

1. Bump the version (Android `versionCode`/`versionName`, iOS `MARKETING_VERSION` to match).
2. Release launch check, then Release to Google Play (google play, internal).
3. Promote to production.
4. iOS App Store upload with the same version, then iOS App Store listing.
5. Submit for review in App Store Connect (Apple's API can't answer App Privacy or set prices).
