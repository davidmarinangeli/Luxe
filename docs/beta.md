# Luxe beta and screen checks

The dock stays on its stand. Work in progress reaches the owner's own phone as a separate app,
and every pull request shows what its screens look like before anyone installs anything.

## Luxe beta (your phone)

- **What**: `com.luxe.companion.beta`, label "Luxe beta". It installs next to the dock's app and
  any "Luxe test" build, with its own data. Same screens as the dock (landscape, 829 dp design width).
- **When**: `.github/workflows/beta.yml` runs on every push to a pull request of this repository
  (and on "Run workflow"). It builds the release type with `-Pbeta`, signs it with the same
  `DEBUG_KEYSTORE` secret as the Release workflow, and publishes a **pre-release** `beta-<N>` with
  `luxe-<N>.apk`. The PR gets one comment that it keeps up to date with the newest beta.
  Only the newest 8 betas are kept.
- **The dock never sees them**: the dock reads `releases/latest`, which GitHub never points at a
  pre-release; and the package name differs anyway.
- **Updates**: Luxe beta checks on start and every 30 minutes, takes the newest `beta-*`
  pre-release whichever PR it came from, downloads it and asks Android to install it as soon as no
  shot is running. A normal phone asks for one tap ("Update"). Care → app row shows
  `beta.<N> · PR #<n> · <sha>`, and "Check for updates" works as on the dock.
- **Public**: the repository is public, so the betas are too. They carry no Gemini key and no
  GitHub token; type a Gemini key in Settings → AI & Dock on the phone.

### First install (once)

1. On the phone, open the repository's Releases page, find the newest "Luxe beta" pre-release and
   download `luxe-<N>.apk`.
2. Open it; allow the browser to install apps when Android asks; install.
3. Open Luxe beta. When the first update comes, Android asks once more to let **Luxe beta** install
   apps: allow it. From then on each new beta is one tap.
4. Optional: Settings → AI & Dock → "Load demo data" fills a fresh install with two coffees, a few
   shots, a puck and an inventory (the same data the screen renders use; `data/DemoData.kt`).
5. Allow the microphone when the app asks if you want to try the pump/grinder ear.

## Screen checks on each PR (for review without a device)

`.github/workflows/ui-shots.yml` renders every screen on the JVM (`testDebugUnitTest -Pshots`,
Robolectric with native graphics: `AllScreensShots`, `CoachScreenShots`, `CareScreenShots`,
`SetupScreenShots`) for the PR and for its base, compares them (`tools/ci/shot_diff.py`: a screen
counts as changed when more than 0.05 % of its pixels differ visibly) and comments on the PR with
before | after images of only the changed and new screens. Images are stored on the `ci-shots`
branch under `pr-<N>/<sha>/` (removed when the PR closes); every PR render is in the run's
`screens` artifact for 14 days. The unit tests run in the same pass and fail the check when they fail.

Claude reads the same renders before asking for a look on the phone; the phone is for feel,
motion, sound and sensors, which the renders cannot show.
