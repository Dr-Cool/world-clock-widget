# World Clock Widget

A minimal Android home-screen widget that shows, on a **single horizontal line**,
four segments. Each segment is a **small white city name above a larger white
24-hour time**, on a **fully transparent background**:

```
  Paris         Brasília        New York        Alarm
  14:32           09:32           08:32         07:00
```

- **White text over a fully transparent background** (no background, no frame).
- Times for **Europe/Paris**, **America/Sao_Paulo** (Brasília time) and
  **America/New_York**, always in **24-hour format**, computed from Android's
  built-in IANA timezone database, so daylight-saving switches always match the
  native Clock app's world clocks.
- The fourth segment shows **"Alarm"** in the same small-label style, with the
  **next alarm scheduled in the native Clock app** below it, read live from the
  system (`AlarmManager.getNextAlarmClock()`). If no alarm is set, it shows
  **"--:--"** (dashes instead of numbers). If the next alarm is not today, an
  abbreviated weekday is shown (e.g. `Mon 07:00`).
- **Tapping the widget opens the native Clock app** (alarm list), via the
  standard `ACTION_SHOW_ALARMS` intent.
- Refreshes every minute, and immediately after boot, timezone/time changes,
  alarm changes and app updates.
- Text auto-scales to fit the widget size (resize it horizontally/vertically;
  4×1 cells by default).
- No ads, no internet, no special permissions beyond opening the clock and
  receiving boot completion. Java only, no third-party dependencies.

## How the APK is produced

The debug APK produced by any of the three methods below is signed with an
auto-generated debug key, which is perfectly fine for installing on your own
devices ("Unknown sources" / "Install unknown apps" must be allowed for your
browser or file manager).

### Option A — GitHub builds it for you (no local install)

1. Create a GitHub repository and push this folder to it (the repo already
   contains `.github/workflows/build-apk.yml`).
2. Open the **Actions** tab → the "Build APK" workflow runs automatically.
3. When it finishes, download the `world-clock-widget-debug-apk` artifact,
   unzip it, and you get `app-debug.apk`.
4. Copy it to your phone and open it to install.

### Option B — Android Studio

1. Install [Android Studio](https://developer.android.com/studio) (bundles JDK + Android SDK + Gradle).
2. **File → Open** this folder. If Android Studio asks about the missing Gradle wrapper, accept its default (it repairs it automatically) or run **File → Sync Project with Gradle Files**.
3. **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. APK location: `app/build/outputs/apk/debug/app-debug.apk`.

### Option C — Command line

Requirements: JDK 17 and Gradle 8.7+ on your PATH.

```bash
cd world-clock-widget
gradle assembleDebug
# APK at app/build/outputs/apk/debug/app-debug.apk
```

With `adb` connected:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Adding the widget to your home screen

Long-press an empty area of the home screen → **Widgets** → **World Clock Widget**
(4×1 by default) → drop it where you want.

## Design notes & limitations

- **Why the three zones are fixed:** Android does not let a third-party app read
  the native Clock app's world-clock list (each clock app keeps it in private
  app storage). The widget therefore renders exactly the three zones you asked
  for, using the same system timezone data the Clock app uses. To change them,
  edit `ZONE_IDS` and the labels in
  `app/src/main/res/layout/world_clock_widget.xml` / `values/strings.xml`.
- **Next alarm** comes from the system alarm clock, which is what the native
  Clock app sets, so it is always accurate regardless of which clock app you use.
- The widget updates via a non-wakeup minute alarm (battery friendly): while
  the screen is off the system sleeps and the widget refreshes as soon as the
  device wakes.
- The text has a subtle dark shadow so it stays readable on light wallpapers;
  remove the `android:shadow*` attributes in
  `app/src/main/res/layout/world_clock_widget.xml` if you want pure flat white.

## Project layout

```
world-clock-widget/
├── .github/workflows/build-apk.yml      # CI: builds the APK on every push
├── settings.gradle / build.gradle / gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/pedro/worldclockwidget/
        │   └── WorldClockWidgetProvider.java   # all the logic
        └── res/
            ├── layout/world_clock_widget.xml   # the one-line layout
            ├── xml/world_clock_widget_info.xml # widget metadata (4x1, resizable)
            ├── values/strings.xml
            └── drawable/ic_launcher.xml            # vector launcher icon
```
