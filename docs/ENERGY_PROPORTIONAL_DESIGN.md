# Energy-proportional design

An idle phone should use almost nothing, and a busy one only what its work needs.

**Nothing here has been measured on a phone yet.** The "after" column says what the code does now. The
percentages are targets to check with the steps at the end, not results.

## Where the energy went, and what changed

| Bottleneck | Before | After |
|---|---|---|
| Bluetooth scan in the background | `SCAN_MODE_BALANCED` always, listening about 25% of the time | `BALANCED` while the app is open, `LOW_POWER` (about 10%) otherwise; 10 s a minute in Conservation mode, as before |
| Strangers' Bluetooth devices | Filtered by service UUID | Same `ScanFilter`. The Bluetooth chip applies it where it has filter slots, so the processor can sleep |
| Wi-Fi Aware and Direct | On all the time | Asleep in the background 2 minutes after the last large transfer. 3 minutes of looking in every 15 |
| Call link | Closed 3 s after the call | Same |
| PRoPHETv2 summary, name, gateway beacons | Together, but each link on its own 5-minute timer | All links at the same 5-minute mark |
| Retry timer of each link | Every 30 s, each at its own moment | Every 30 s, all at once |
| DHT polls in the background | New in 6D | Every 15 minutes, at the same mark as the Wi-Fi look |
| Texts written in a row, over the DHT | New in 6D | Gathered for 3 s, sent in one round |
| DHT downloads | New in 6D | Only chunks of messages not seen yet, by cursor |
| First part and last part of a file | Up to 4 synced writes | One |
| Finished file leaving the queue | One synced write for every remaining part, often over 100 | One |
| DHT round | One synced write for every message | One for everything that arrived from a friend |
| Same photo to a second friend | Reed-Solomon again | Shards reused, found by SHA-256 (last file, up to 2 MB) |

`synchronous=FULL` stays everywhere. A batch is one transaction: it is there completely or not at all,
and a message is confirmed to the sender only after it is on the flash.

## When Wi-Fi does not sleep

Sleeping must not cost a message. Wi-Fi Aware and Direct stay on while any of these holds:

- the app is open, or a call is running,
- something of ours waits to be sent,
- more than 100 kB moved within a minute, over any radio. Both phones see that, so both wake their
  Wi-Fi and a file that began over Bluetooth continues over Wi-Fi,
- somebody is connected over Wi-Fi alone,
- Bluetooth is off or missing.

The looks happen at the same clock time on every phone, so two sleeping phones meet. Code: `mesh/Energy.kt`.

**What it costs.** A phone in the background, with nothing to send, beyond Bluetooth range but within
Wi-Fi range, may be found up to 15 minutes later. Finding a phone over Bluetooth can take some seconds longer
while the app is closed. Speed of an open link and call quality are not touched.

## Not done

- **Skipping transfers of files the friend already has.** The answer would tell the sender what others have sent
  to them.
- **Wake-ups through `AlarmManager`.** In deep sleep the 15-minute marks can slip. Exact alarms would cost more than
  they bring, as Bluetooth still wakes the phone.
- **Longer hello interval.** It would also slow down routing and gateway news.

## Targets

For a phone lying still, screen off, one friend linked over Bluetooth, 8 hours:

| | Target |
|---|---|
| Battery used by Nexus | under 1% an hour |
| Bluetooth scan energy against v0.1.1 | at least 40% less |
| Wi-Fi Aware/Direct on time | at most 20% (3 of 15 minutes) |
| Wake-ups by the link timers | no more with 4 links than with 1 |

## How to measure

Use two real phones; emulators have no radios. Compare v0.1.1 and this version on the same phone.

```sh
adb shell dumpsys batterystats --reset
adb shell dumpsys battery unplug          # counts as on battery although the cable is in
# Lock the screen and leave the phone alone for some hours, then:
adb shell dumpsys batterystats --charged org.nexus.app > nexus-battery.txt
adb shell dumpsys battery reset
```

In `nexus-battery.txt` look at:
- `Estimated power use (mAh)`: the line of the app's UID,
- `Bluetooth Scan` and its background time,
- `Wifi` running and scan times,
- `Wake lock` and the CPU times.

`adb shell dumpsys bluetooth_manager` lists the scans of each app with their mode.
`adb shell dumpsys wifiaware` and `adb shell dumpsys wifip2p` show whether those radios are on.
`adb bugreport` and Battery Historian draw it as a timeline.
