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

## Building

Requires JDK 21 and the latest stable Android Studio.

```bash
./gradlew :app:assembleDebug
```
