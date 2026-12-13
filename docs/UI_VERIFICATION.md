# Pre-delivery UI verification (no emulator)

Standard adopted 2026-11-23 (user decision, all projects): main screens are
verified on the JVM before delivery — screenshot tests (Roborazzi) plus
Robolectric transition/logic tests — to catch layout collapse, clipping and
broken transitions without a device. Bodily-sensation checks stay in the
device queue.

Tiered runs (user decision 2026-11-24): during iteration, run logic/unit
tests plus screenshot tests ONLY for the screens changed in that iteration;
run the FULL screenshot suite once, at the final pre-delivery check.

Re-applied on master 2026-12-07 (v1.1.0): the suite was ported from the old
feature branch to master (PR #20–#23 era code) and the goldens re-recorded,
because the screens changed (feeling records, new settings entries).

## How to run (this build VM)

```sh
./run-tests.sh           # verify all modules against the goldens
./run-tests.sh record    # (re)record the goldens
./run-tests.sh mobile    # one module only (or: wear)
```

`run-tests.sh` is the supported path here: Gradle compiles, then JUnitCore
runs the suite in a single modest JVM. The Gradle daemon + test worker
combination was repeatedly OOM-killed on this VM, and the Roborazzi Gradle
plugin (1.79) resolves goldens under `build/outputs/roborazzi`, while this
project keeps goldens in `src/test/screenshots` — `run-tests.sh` passes
`-Droborazzi.output.dir` accordingly. Everything runs under the VM-wide
build lock (`with-build-lock.sh`, via `build.sh` / self-wrap).

## Coverage

mobile (`mobile/src/test/kotlin/com/omamoripet/mobile/ui/`):
- `MobileScreenshotTest` (Roborazzi, SDK 35, 411x891dp):
  home first screen (phone-only default), home calm + watch connected,
  onboarding entry (page 1), history (empty), settings (default),
  home on a low-reserve day and on a body-change day (reasons opened).
  Onboarding pages rendered on their own (motion off, final state):
  a question page (question and options only), the 1-week value page,
  step 1 (pet highlighted) and step 3 (feelings row highlighted).
  Goldens: `mobile/src/test/screenshots/` (5 of them visually inspected
  2026-11-23 — all render fully, no collapse; the 4 onboarding page
  goldens visually inspected 2026-12-13).
- `MobileNavigationTest` (Robolectric): onboarding Next advances to the
  first question; home "1-min Breath" button fires its callback.

wear (`wear/src/test/kotlin/com/omamoripet/wear/ui/`):
- `WearScreenshotTest`: watch home at 227x227dp. Golden in
  `wear/src/test/screenshots/`. Note: under Robolectric the wear theme
  renders light, so status/button text looks pale; on real Wear OS (dark)
  it is the app's dark theme. Layout itself is verified.

## Environment notes

- Robolectric is pinned to 4.14.1: 4.18.1's SDK-35 android-all
  (`14663667-2-i7`) aborted in native graphics ("Unable to find static
  field mNativePtr") on this VM. 4.14.1 + Roborazzi 1.79.0 works.
- Robolectric's android-all jar is pre-fetched to
  `.local/robolectric-deps/` and resolved offline
  (`robolectric.offline=true`); without that directory the build falls
  back to the local mirror repo (see `mobile/build.gradle.kts` /
  `wear/build.gradle.kts` testOptions).
- Roborazzi rule capture type is `None` + explicit
  `onRoot().captureRoboImage()`: the rule-driven LastImage/AllImage modes
  fail with "captureRoot is required" in this setup (same finding as the
  sibling projects).
- Wear unit tests need the unit-test manifest/config generated once by a
  Gradle test run (`./build.sh :wear:testDebugUnitTest`); afterwards
  `run-tests.sh` works standalone.

Result on 2026-11-23: mobile OK (11 tests), wear OK (1 test), verify mode.
