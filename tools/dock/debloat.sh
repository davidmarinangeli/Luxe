#!/usr/bin/env bash
# Debloat the Mi A2 Lite dock phone (daisy, Android 10) over adb.
#
# Uses `pm uninstall -k --user 0`: the app is removed for the user, its APK stays in
# /system, so nothing is permanently lost. Undo one package with:
#   adb shell cmd package install-existing <package>
# A factory reset also brings everything back.
#
# Usage: tools/dock/debloat.sh            # remove everything in the lists below
#        tools/dock/debloat.sh --dry-run  # only print what would be removed
set -u

DRY=false
[ "${1:-}" = "--dry-run" ] && DRY=true

# Apps the setup wizard / Play Store pulled in after the wipe.
AUTO_INSTALLED=(
  com.google.android.apps.magazines        # Google News
  com.google.android.apps.tachyon          # Meet
  com.google.android.keep                  # Keep Notes
  com.google.android.videos                # Google TV
  com.google.android.calculator
)

# Xiaomi / factory / OEM extras.
XIAOMI=(
  android.autoinstalls.config.Xiaomi.daisy # pushes apps at first setup
  com.mi.AutoTest                          # factory test
  com.mi.global.bbs                        # Mi Community
  com.miui.bugreport
  com.miui.fm
  com.miui.spock                           # Xiaomi analytics
  com.caf.fmradio
  com.huaqin.diaglogger                    # ODM diagnostics logger
  com.goodix.gftest                        # fingerprint test tool
  com.fingerprints.sensortesttool          # fingerprint test tool
)

# Google consumer apps the dock never uses.
GOOGLE_APPS=(
  com.android.chrome                       # WebView stays (com.google.android.webview)
  com.google.android.youtube
  com.google.android.gm                    # Gmail
  com.google.android.apps.maps
  com.google.android.apps.photos
  com.google.android.googlequicksearchbox  # Google app / Assistant
  com.google.ar.lens
  com.google.android.apps.wellbeing
  com.google.android.projection.gearhead   # Android Auto
  com.google.android.apps.nbu.files        # Files by Google (system picker stays)
  com.google.android.marvin.talkback
  com.google.android.apps.turbo            # Device Health Services
  com.google.android.feedback
  com.google.android.deskclock
  com.android.egg                          # Easter egg
  com.android.dreams.phototable
  com.android.wallpaper.livepicker
  com.android.bips                         # print service
  com.android.printspooler
  com.google.android.printservice.recommendation
)

# Phone / SMS / contacts apps. Safe without a SIM; skip this group if a SIM goes in.
TELEPHONY_APPS=(
  com.google.android.dialer
  com.google.android.apps.messaging
  com.google.android.contacts
  com.google.android.calendar
)

remove() {
  for p in "$@"; do
    if $DRY; then
      echo "would remove $p"
    else
      printf '%-48s ' "$p"
      adb shell pm uninstall -k --user 0 "$p" 2>&1 | tr -d '\r'
    fi
  done
}

remove "${AUTO_INSTALLED[@]}" "${XIAOMI[@]}" "${GOOGLE_APPS[@]}" "${TELEPHONY_APPS[@]}"
