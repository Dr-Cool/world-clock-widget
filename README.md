# World Clock Widget

A minimal Android home-screen widget that shows, on a **single horizontal line**,
four segments, plus a **UK-style weekday-and-date line at the bottom**. Each
segment is a small white label above a larger white 24-hour time, on a **fully
transparent background**:

```
  Paris         Brasília        New York        ⏰  Mon
  14:32           09:32           08:32         07:00
            Wednesday, 7 December 2026
```

- **White text over a fully transparent background** (no background, no frame).
- The label row is a fixed 16dp tall on every segment, so the city names and
  the alarm symbol are **vertically aligned**.
- The **bottom line** shows the weekday and date in UK style
  ("Wednesday, 7 December 2026"), in the **same font and size as the city
  names** (sans-serif-light, 10sp), centered under the whole line.
- Times for **Europe/Paris**, **America/Sao_Paulo** (Brasília time) and
  **America/New_York**, always in **24-hour format**, computed from Android's
  built-in IANA timezone database, so daylight-saving switches always match
  the native Clock app's world clocks. Time font is large (26sp by default,
  auto-scales between 12sp and 40sp to fit the widget).
- The fourth segment shows a **white alarm-clock symbol** (vector drawable, so
  it is always white, never a colored emoji) with an 8dp gap before the
  weekday text. The abbreviated **weekday appears only when the next alarm is
  tomorrow or later**; when the alarm is today or no alarm is set, only the
  symbol is shown. The time below is the **next alarm scheduled in the native
  Clock app**, read live from the system (`AlarmManager.getNextAlarmClock()`).
  If no alarm is set, it shows **"--:--"** (dashes instead of numbers).
- **Tapping the widget opens the native Clock app** (alarm list), via the
  standard `ACTION_SHOW_ALARMS` intent.

## Minute refresh and timing accuracy

The widget updates once per minute, scheduled 100 ms after the minute boundary
with an **exact alarm** whenever the system allows it, so the minute changes
within a fraction of a second of the system clock.

- On **Android 12 or newer**, exact alarms need one manual grant, because the
  app is sideloaded: open **Settings → Apps → World Clock Widget → Alarms &
  reminders** (on some devices: App info → Additional permissions) and enable
  it. Until you do, the system batches the tick and the widget can lag up to
  ~10 seconds behind the clock.
- On **Android 11 or older**, exact alarms work out of the box, no setting
  needed.
- The tick is a **non-wakeup** alarm: while the screen is off the device sleeps
  right through it and the widget refreshes when the screen wakes.
- The widget also refreshes immediately after boot, timezone/time changes,
  alarm changes and app updates.

## How the APK is produced

The debug APK produced by any of the three methods below is signed with an
auto-generated debug key, which is fine for installing on your own devices
("Unknown sources" / "Install unknown apps" must be allowed for your browser
or file manager). Note: each CI runner generates a fresh debug key, so when
updating from a previously installed build, uninstall the old app first.

### Option A — GitHub builds it for you (no local install)

1. Push this folder to a GitHub repository (it already contains
   `.github/workflows/build-apk.yml`).
2. Open the **Actions** tab → the "Build APK" workflow runs automatically.
3. When it finishes, download the APK from the repository's **Releases** page
   (or the `world-clock-widget-debug-apk` artifact of the run).
4. Copy it to your phone and open it to install.

### Option B — Android Studio

1. Install [Android Studio](https://developer.android.com/studio).
2. **File → Open** this folder. If asked about the missing Gradle wrapper,
   accept the default repair.
3. **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. APK location: `app/build/outputs/apk/debug/app-debug.apk`.

### Option C — Command line (JDK 17 + Gradle 8.7+)

```bash
cd world-clock-widget
gradle assembleDebug
# APK at app/build/outputs/apk/debug/app-debug.apk
```

## Adding the widget to your home screen

Long-press an empty area of the home screen → **Widgets** → **World Clock Widget**
(4×1 by default) → drop it where you want.

## Design notes & limitations

- **Why the three zones are fixed:** Android does not let a third-party app
  read the native Clock app's world-clock list (each clock app keeps it in
  private app storage). The widget therefore renders exactly the three zones
  you asked for, using the same system timezone data the Clock app uses. To
  change them, edit `ZONE_IDS` in `WorldClockWidgetProvider.java` and the
  labels in `res/values/strings.xml` + `res/layout/world_clock_widget.xml`.
- **Next alarm** comes from the system alarm clock, which is what the native
  Clock app sets, so it is always accurate regardless of which clock app you
  use.
- **Date line** is always in UK English ("Wednesday, 7 December 2026"),
  independent of the device language, exactly as requested. To make it follow
  the device language instead, change `Locale.UK` to `Locale.getDefault()`
  in `WorldClockWidgetProvider.java`.
- The text has a subtle dark shadow so it stays readable on light wallpapers;
  remove the `android:shadow*` attributes in
  `app/src/main/res/layout/world_clock_widget.xml` for pure flat white.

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
            ├── layout/world_clock_widget.xml   # the one-line layout + date line
            ├── drawable/ic_launcher.xml        # vector launcher icon
            ├── drawable/ic_alarm.xml           # white alarm symbol
            ├── xml/world_clock_widget_info.xml # widget metadata (4x1, resizable)
            └── values/strings.xml
```
