# Dock phone: rooting and kiosk setup plan (Mi A2 Lite)

Status (2026-11-12): **rooted.** Phases 0–3 done: bootloader unlocked (`unlocked: yes`,
verified boot orange), phone set up with no Google account and no screen lock, Magisk 31.1
on slot `_b`, adb shell granted root, root survives reboot. Phase 4 done 2026-11-12:
`tools/dock/debloat.sh` removed 39 packages for user 0 (all "Success"); after a reboot the
only user apps are Luxe and Magisk, root and the app work. Kept: Play Store, Play
Services, WebView, Gboard, launcher, Settings, file picker. Phase 6 done 2026-11-12:
`tools/dock/charge-cap.sh` runs at boot as `/data/adb/service.d/luxe-charge-cap.sh`
(DRAIN > 80 %, HOLD at 80, CHARGE ≤ 75, forced charge < 40 %). All three modes tested.
Long-run check (does it settle and hover 75–80 over a day?) still open. Phase 5 done
2026-11-12: Luxe is device owner, home app and in lock task; boots straight into it.

### Kiosk (Phase 5, as built)

- Code: `app/src/main/java/com/luxe/companion/kiosk/Kiosk.kt` (`DockAdminReceiver` +
  policies), `res/xml/device_admin.xml`, manifest (HOME intent filter,
  `launchMode=singleTask`, `lockTaskMode=if_whitelisted`, admin receiver), and
  `MainActivity.onResume` → `Kiosk.applyPolicies` + `Kiosk.enter`. Everything is a no-op
  when the app is not device owner.
- Set once (phone must have no accounts):
  `adb shell dpm set-device-owner com.luxe.companion/.kiosk.DockAdminReceiver`.
- Policies: lock task for our package only, lock-task features = power menu only (no
  Home, Recents, notifications), persistent HOME = `MainActivity`, keyguard disabled,
  status bar disabled. Screen stays on via `FLAG_KEEP_SCREEN_ON` (works in charge-cap
  DRAIN too, when USB input is suspended). Dimming when idle is not built yet.
- **Hidden exit: 7 quick taps (each within 1 s of the last) on the empty middle of the
  left rail**, beside the notch, slightly to the right of the cutout (the panel does not
  sense touches inside the notch itself). It leaves lock task, re-enables the status bar
  and opens Settings. Pressing Home goes back to Luxe and locks again.
- Tested 2026-11-12: Home/Recents keys stay in Luxe; exit → Settings, lock task NONE;
  Home → Luxe, LOCKED; reboot → Luxe, LOCKED, no keyguard, screen on past the 60 s
  timeout. Note for testing: `adb shell input tap` is ~0.85 s per tap (new JVM each
  time), too slow for the gesture; inject raw `input_event`s into `/dev/input/event1`
  (goodix-ts, portrait raw coords, rotation 90: raw x = 1080 − y, raw y = x).
- Updating the app: `adb install -r` works as usual for the device owner.
- **Removing device owner** (not possible from Settings, the app has no "remove" path):
  with root, `adb shell "su -c 'rm /data/system/device_owner_2.xml
  /data/system/device_policies.xml'"` then reboot. Without root: factory reset.

### Charge cap (Phase 6, as built)

- Measured on daisy at 100 % on USB: `battery_charging_enabled=0` → battery ~0 mA and
  USB stays online (HOLD); `charging_enabled=0` → USB input suspended, battery drains
  ~190–270 mA (DRAIN). adb keeps working in both.
- State: `adb shell su -c 'cat /data/adb/luxe-charge.state'` → e.g.
  `1794439203 DRAIN cap=100 temp=277 status=Discharging` (temp in tenths of °C).
- Change limits without reinstalling: `/data/adb/luxe-charge.conf` with `MAX=.. MIN=..`
  (read every 60 s; delete it to go back to 80/75).
- Turn off: `touch /data/adb/luxe-charge.disable` (both switches on, script exits);
  delete the file and reboot to resume. Uninstall: remove the service.d file and reboot.
- Update: push `tools/dock/charge-cap.sh`, copy as root to
  `/data/adb/service.d/luxe-charge-cap.sh`, `chmod 755`, reboot. Note
  `adb shell su -c 'a && b'` runs only `a` as root; wrap it: `adb shell "su -c 'a && b'"`.
- **Magisk environment:** because the patched image was flashed by hand, Magisk's
  `/data/adb/magisk/` was empty and the daemon logged "Magisk environment incomplete,
  abort", skipping all boot scripts (root itself still worked). Fixed by copying the
  APK's `busybox magisk magiskboot magiskinit magiskpolicy init-ld` (from
  `lib/arm64-v8a/lib*.so`) and `util_functions.sh boot_patch.sh addon.d.sh` into
  `/data/adb/magisk/` as root, mode 755. Check with `grep service.d /cache/magisk.log`.
- Battery level shown to the app: `BatteryManager` works without root; status reads
  "Discharging" in HOLD (current ~0) because the battery is neither charging nor in use.

Known boot noise, harmless: vendor service `qti-testscripts` gets SIGABRT ~34 s into boot
(shows in `logcat -b crash` as `init` pid ≠ 1). It is a Qualcomm test oneshot, not Magisk.

### How the root was actually done (differs from the generic steps below)

- The Magisk app's file-picker flow was unreliable when driven over adb, so the image was
  patched with Magisk's own `boot_patch.sh` run over adb in `/data/local/tmp`, using the
  APK's `assets/boot_patch.sh`, `util_functions.sh` and `lib/arm64-v8a/lib*.so` renamed
  without `lib`/`.so`.
- **daisy is legacy system-as-root** (`/` is `/dev/root`): you must patch with
  `KEEPVERITY=true KEEPFORCEENCRYPT=true LEGACYSAR=true`. Without `LEGACYSAR` the kernel
  keeps `skip_initramfs` and boots stock with no Magisk (first attempt did exactly that).
  The good patch prints `Patch @ … [736B69705F…] -> [77616E745F…]`.
- `fastboot boot <img>` works on daisy and was used to test before flashing.
- Flashed with `fastboot flash boot_b magisk_patched-v31.1-V11.0.21.0.img` (active slot).
  Slot `_a` untouched.
- Magisk 31.1 has **no root prompt**: grant apps ahead of time in Magisk → Superuser → +.
  Only *Shell* (`com.android.shell`) is granted. The Luxe app will need adding there if it
  ever uses `su` directly (the charge cap runs as a Magisk boot script instead, no grant).
- Files in `/Volumes/ExtremeSSD/daisy-root/`: `magisk_patched-v31.1-V11.0.21.0.img`
  (SHA-256 `7cd5b974…14d42f77`). Unroot: `fastboot flash boot_b boot-stock-V11.0.21.0.img`.
- Root reads `charging_enabled=1` on the battery node, so the Phase 6 switch is reachable.

## What the phone is today (read over adb, 2026-11-11)

| Item | Value |
|---|---|
| Codename | `daisy` (Android One, A/B partitions, no recovery partition) |
| Build | `V11.0.21.0.QDLMIXM`, Android 10, the last official build (device is EOL) |
| Bootloader | **locked** (`ro.boot.flash.locked=1`, verified boot green) |
| OEM unlocking toggle | **off** (`sys.oem_unlock_allowed=0`) |
| Active slot | `_b` |
| Stay awake while charging | off (`stay_on_while_plugged_in=0`) |
| Charge control in kernel | `/sys/class/power_supply/battery/charging_enabled` and `battery_charging_enabled` exist (root needed to write) |
| Bloat found | YouTube, Gmail, Play Music, Drive, Maps, Chrome, Play Movies, Photos, Mi FM, Mi Community, Mi File Manager, Mi Drop, Mi bug report, `com.miui.spock`, `com.mi.AutoTest`, plus 16 user apps |

## Honest note first: what root is actually needed for

| Problem | Needs root? | Fix |
|---|---|---|
| Bloatware | **No** | `pm uninstall -k --user 0 <pkg>` over adb removes it for the user; reversible with `cmd package install-existing <pkg>` |
| Screen always on while wired | **No** | `settings put global stay_on_while_plugged_in 7`, or better the app holds the screen on itself (`FLAG_KEEP_SCREEN_ON`) so it can still dim when idle |
| Lock screen / app opens on tap | **No** | Screen lock = None, and the app becomes the phone's launcher (HOME activity), so it is what you see on wake and at boot. For a true kiosk: make the app **device owner** (`dpm set-device-owner`) and use lock-task mode, which also hides the status bar and nav buttons |
| **80% charge cap** | **Yes** | Write `charging_enabled` with hysteresis (stop at 80, resume at 75) |
| Silencing system updates / Google services, killing background junk for good | Helps | Freeze or remove system packages, run boot scripts |

So root is really about the **charge cap** (deferred until now because of "no root") and
about having full control of a single-purpose device. Since the bootloader unlock wipes the
phone anyway, it is the right moment to also set up device owner (it needs a phone with no
accounts on it).

Recommendation: **do it**. The phone is a dedicated appliance, has no banking or
Play-Integrity-sensitive apps, will never get another OTA, and the charge cap is the main
battery-safety item left open.

## Costs and risks

- **Unlocking wipes the phone.** Only the app's test shots are on it; nothing to keep.
- Every boot shows an "unlocked bootloader" warning for ~5 s. Cosmetic; the app still
  starts at boot afterwards.
- Brick risk is low: A/B slots plus Xiaomi's official fastboot image (`flash_all.sh`
  works from the Mac) restore stock. **Never flash firmware older than V11.0.21.0**
  (anti-rollback, VERIFY for daisy).
- Root is a security downgrade. Acceptable for a phone on the kitchen Wi-Fi that only runs
  this app; keep the Gemini key the only secret on it.

## Phase 0: before anything (Mac side) — DONE 2026-11-11

Everything lives in `/Volumes/ExtremeSSD/daisy-root/` (outside the repo, 4.6 GB):

| File | Source | Check |
|---|---|---|
| `daisy_global_images_V11.0.21.0.QDLMIXM_20210630.0000.00_10.0_5cab9352ea.tgz` (1,497,933,176 B) | `https://cdnorg.d.miui.com/V11.0.21.0.QDLMIXM/<file>` (same ETag on bn/hugeota/aliyun mirrors) | MD5 `5cab9352eaf508edd2a4ed034683e252`, matches the hash prefix in the filename |
| `daisy_global_images_V11.0.21.0.QDLMIXM_10.0/` | extracted archive, 3.1 GB | restore scripts + `images/` |
| `boot-stock-V11.0.21.0.img` (29,766,986 B) | copy of `images/boot.img` | SHA-256 `269d2b21…a7b225` |
| `Magisk-v31.1.apk` (10,679,283 B) | GitHub `topjohnwu/Magisk` release v31.1 (2026-10-25) | SHA-256 `89cefac0…c26ac6e7`, matches GitHub's published digest |

- fastboot 37.0.0 on the Mac (Android SDK platform-tools).
- Restore to full stock: `./flash_all.sh` from the extracted folder (wipes, flashes both
  slots, sets slot `a`, reboots). Its anti-rollback check: package index **1**; it refuses
  if the phone reports a higher `rollback_ver`. Check with `fastboot getvar rollback_ver`
  once in fastboot mode.
- **Never run `flash_all_lock.sh` / `flash_all_lock_crc.sh`**: they re-lock the
  bootloader, which with a modified boot image can leave the phone unbootable.
  `flash_all_except_storage.sh` restores stock without wiping data.

## Phase 1: unlock the bootloader

1. On the phone: Settings → About phone → tap Build number 7× → Developer options →
   **OEM unlocking: on** (the phone may need to be online once for this toggle).
2. `adb reboot bootloader`
3. `fastboot devices` (must list the phone)
4. `fastboot flashing unlock` (on daisy `fastboot oem unlock` also works). Confirm on the
   phone with the volume keys + power. **This wipes the phone.** No Mi account wait is
   needed on Android One devices.
5. Phone reboots into setup.

## Phase 2: minimal setup (do not add a Google account yet)

1. Go through setup offline, **skip the Google account**, screen lock **None**.
2. Join Wi-Fi, enable Developer options and USB debugging again, authorise the Mac.
3. Set `Stay awake` off for now (the app will own the screen) and turn off automatic
   system updates.

## Phase 3: root with Magisk (patched boot image)

1. `adb install Magisk-vXX.apk`
2. `adb push boot.img /sdcard/Download/`
3. In Magisk: Install → Select and patch a file → `boot.img`. It writes
   `/sdcard/Download/magisk_patched-XXXX.img`.
4. `adb pull /sdcard/Download/magisk_patched-XXXX.img`
5. `adb reboot bootloader`
6. First **test boot without flashing**: `fastboot boot magisk_patched-XXXX.img`.
   If it boots and Magisk shows "Installed", go back to Magisk → Install → Direct install
   to make it permanent. (If `fastboot boot` is not supported on this bootloader,
   `fastboot flash boot magisk_patched-XXXX.img` writes the active slot `_b`.)
7. Check: `adb shell su -c id` → `uid=0(root)` (approve the prompt in Magisk once for
   the shell).

Way back to stock at any point: `fastboot flash boot boot.img` (unrooted), or the full
`flash_all.sh` from the fastboot image.

## Phase 4: debloat

Run over adb, one package at a time, so anything that breaks is obvious:

```
adb shell pm uninstall -k --user 0 com.google.android.youtube
```

Candidates: YouTube, Gmail, Play Music, Drive, Maps, Play Movies, Photos, Chrome (keep
**Android System WebView**), Mi FM, Mi Community (`com.mi.global.bbs`), Mi Drop,
Mi bug report, `com.miui.spock`, `com.mi.AutoTest`, Mi File Manager, Duo, Google app.
Keep: Settings, launcher (until ours replaces it), WebView, Google Play Services only if
we ever need it (Gemini over plain HTTPS does **not** need it). The full list will go in
a script in the repo (`tools/dock/debloat.sh`) so the setup is repeatable.

## Phase 5: kiosk (no root needed, but now is the time)

1. App changes (next build): declare `MainActivity` as a HOME/launcher activity, keep the
   screen on while on the main screens and dim it via window brightness when idle,
   start on `BOOT_COMPLETED` as a fallback.
2. Make the app device owner while the phone still has no accounts:
   `adb shell dpm set-device-owner com.luxe.companion/.DockAdminReceiver`
   (needs a small `DeviceAdminReceiver` in the app). Then the app can:
   lock-task itself (no status bar, no recents), disable the keyguard, set itself as the
   persistent home app, and keep Wi-Fi on.
3. Escape hatch: a hidden long-press in the app that leaves lock-task mode, so the phone
   is never stuck in the app.

## Phase 6: charge cap at ~80%

The kernel already exposes the switch, so no extra module is strictly needed:

- **Option A (recommended): our own Magisk boot script** in `tools/dock/charge-cap.sh`,
  installed to `/data/adb/service.d/`. Every 60 s it reads
  `/sys/class/power_supply/battery/capacity`; at ≥ 80 it writes `0` to
  `charging_enabled`, at ≤ 75 it writes `1`. About 15 lines, no dependencies, survives
  app crashes.
- Option B: the **ACC** Magisk module (Advanced Charging Controller), which does the same
  with more knobs. Heavier; daisy support: VERIFY.
- Verify for a few hours: `adb shell su -c 'cat /sys/class/power_supply/battery/capacity
  /sys/class/power_supply/battery/status'` should hover between 75 and 80 and show
  "Not charging" above 80, and the phone must still run fully on USB power while not
  charging (VERIFY on this device: some kernels cut input power too).
- The app can show the cap state on the Care screen by reading `capacity` and `status`
  (readable without root via `BatteryManager`).

## Order of work and what I need from you

1. You: turn on **OEM unlocking** (Phase 1 step 1). I cannot do this over adb.
2. ~~Me: verify and download the exact fastboot image and Magisk.~~ Done 2026-11-11.
3. Me with you at the phone: unlock (you press the volume keys), setup, root, debloat,
   charge-cap script, each step confirmed before the next.
4. Me: app changes for launcher/device owner/lock-task in the following build.

## Open items (VERIFY)

- ~~Phone's own `rollback_ver`~~: read in fastboot 2026-11-11 = **1**, same as the
  package, so `flash_all.sh` is allowed. Bootloader: `product: daisy`, slot `b`,
  2 slots. It rejects `fastboot flashing unlock` ("unknown command"): use
  **`fastboot oem unlock`**, which only works after the OEM unlocking toggle is really on
  (otherwise "oem unlock is not allowed"; `sys.oem_unlock_allowed` must read 1).
- Whether `fastboot boot` works on daisy's bootloader.
- Whether writing `charging_enabled=0` keeps the phone powered from USB (expected yes on
  Qualcomm SMB charger kernels).
