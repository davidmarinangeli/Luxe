#!/system/bin/sh
# Luxe dock phone (Mi A2 Lite, daisy): keep the battery between MIN and MAX percent while
# it lives on USB power. Installed as a Magisk boot script:
#   /data/adb/service.d/luxe-charge-cap.sh   (mode 755, runs as root at every boot)
#
# Kernel switches on daisy (measured 2026-11-12 at 100 %, on USB):
#   battery_charging_enabled=0  -> battery current ~0 mA, USB stays online: HOLD
#   charging_enabled=0          -> USB input suspended, battery drains ~270 mA: DRAIN
#
# Modes:
#   cap >  MAX          DRAIN   input off, battery powers the phone down to MAX
#   cap == MAX          HOLD    input on, battery charging off, phone runs from USB
#   cap <= MIN          CHARGE  input on, battery charging on, until cap >= MAX
#   MIN < cap < MAX     keep the previous charge/hold choice (hysteresis)
#
# Safety: below FLOOR both switches are forced on, whatever the mode.
# Kill switch: touch /data/adb/luxe-charge.disable  -> both on, script exits.
# Override limits: /data/adb/luxe-charge.conf with e.g. MAX=80 MIN=75
# Status (one line, overwritten): /data/adb/luxe-charge.state

B=/sys/class/power_supply/battery
DEF_MAX=80
DEF_MIN=75
FLOOR=40
INTERVAL=60
CONF=/data/adb/luxe-charge.conf
STATE=/data/adb/luxe-charge.state
DISABLE=/data/adb/luxe-charge.disable

set_sw() { # $1 = input (charging_enabled), $2 = battery (battery_charging_enabled)
  [ "$(cat $B/charging_enabled)" = "$1" ] || echo "$1" > $B/charging_enabled
  [ "$(cat $B/battery_charging_enabled)" = "$2" ] || echo "$2" > $B/battery_charging_enabled
}

# Wait for boot so the battery driver is settled.
until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 5; done

mode=HOLD
while true; do
  if [ -f "$DISABLE" ]; then
    set_sw 1 1
    echo "$(date +%s) DISABLED" > $STATE
    exit 0
  fi
  MAX=$DEF_MAX; MIN=$DEF_MIN
  [ -f "$CONF" ] && . "$CONF"

  cap=$(cat $B/capacity)
  if [ "$cap" -lt "$FLOOR" ]; then
    mode=CHARGE
  elif [ "$cap" -gt "$MAX" ]; then
    mode=DRAIN
  elif [ "$cap" -ge "$MAX" ]; then
    mode=HOLD
  elif [ "$cap" -le "$MIN" ]; then
    mode=CHARGE
  elif [ "$mode" = DRAIN ]; then
    mode=HOLD
  fi

  case $mode in
    DRAIN)  set_sw 0 1 ;;
    HOLD)   set_sw 1 0 ;;
    CHARGE) set_sw 1 1 ;;
  esac

  echo "$(date +%s) $mode cap=$cap temp=$(cat $B/temp) status=$(cat $B/status)" > $STATE
  sleep $INTERVAL
done
