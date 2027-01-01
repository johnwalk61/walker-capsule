# Walker Capsule

A standalone Dynamic Island for Android, built from the Island core of
[sameerasw/Island](https://github.com/sameerasw/Island) and the island SDK
from [sameerasw/essentials](https://github.com/sameerasw/essentials)
(MIT License — see [LICENSE](LICENSE)).

- Weather comes from Walker Climate's shared provider.
- The Essentials bridge is not included; status bar hiding and permission
  grants use Shizuku directly.
- No accounts, ads, analytics or crash reporting, and no network requests
  of its own.

## Features

- Dynamic Island-style Brief and status-bar surfaces: calls, calendar,
  weather (via Walker Climate), battery, hotspot and device state.
- Call display self-heals for externally answered calls, and calls taken
  over by Walker Call Answer stay entirely silent (no popup or counter).
- Freeze/thaw suspended apps from Brief search (swipe right to unfreeze),
  local hotspot detection and client count via Shizuku.
- Clear widget for notifications and selective call-log clearing.
- Year-round seasonal effects: snow (Dec–Feb), petals (Mar–May), sun
  motes (Jun–Aug) and leaves (Sep–Nov), toggleable in Appearance.
- Suite Grant-all (Shizuku) covering every Walker app, and an in-app
  GitHub updater in About.

## Building

Requires JDK 21 and the latest stable Android Studio.

```bash
./gradlew :app:assembleDebug
```
