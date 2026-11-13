#!/system/bin/sh
# Luxe dock phone (Mi A2 Lite, daisy): turn on double-tap-to-wake on the Goodix touch panel.
# The stock ROM leaves /proc/tp_wakeup_gesture at 0 even though Settings says it is on.
# Installed as a Magisk boot script (2026-11-12):
#   adb push tools/dock/dt2w.sh /data/local/tmp/luxe-dt2w.sh
#   adb shell su -c 'cp /data/local/tmp/luxe-dt2w.sh /data/adb/service.d/ && chmod 755 /data/adb/service.d/luxe-dt2w.sh'
# The app lets the screen turn off after 12 h of no use; a double tap (or the power button)
# then wakes the phone straight into the app (no keyguard).
until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 5; done
sleep 10
echo 1 > /proc/tp_wakeup_gesture
