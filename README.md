# Portal Pasażera (Android prototype)

A modern native Android application inspired by **Portal Pasażera** (Polish passenger rail portal) — redesigned with a clean, high-contrast UI and a few smart commuter features.

Built with **Kotlin + Jetpack Compose + Material 3**. The project includes realistic mock data so it runs interactively out of the box (no backend required).

> Verified: the debug APK was assembled successfully with JDK 17, Gradle 8.9 and Android SDK 35 during development (`:app:assembleDebug`), so the project compiles and packages as-is.

## What’s included

### Core functionality
- **Live Station Board (Departures / Arrivals)** with an explicit data-source badge (`LIVE` / `CACHE` / `OFFLINE` / `NO SOURCE`)
  - Station selector with instant autocomplete (Polish stations/cities)
  - Departures/Arrivals tabs
  - **Day navigation**: previous/next day arrows and a date dialog (yesterday / today / tomorrow)
  - **Time period chips** for today (Earlier / Now / Later) and a **time-of-day filter** (all day, 00-06, 06-12, 12-18, 18-24)
  - **Archive statuses** for services that already left ("Departed", "Departed +N min", "Arrived")
  - Category filters: `EIP`, `IC`, `TLK`, `REGIO`, `KM`, `SKM`
  - Scheduled vs. actual time, delay badges (`On time`, `+N min`, `Cancelled`, `Boarding`)
  - Platform/track numbers with platform-change highlighting
  - Carrier and via-stations info
  - Pull-to-refresh to simulate live updates

- **Point-to-Point Route Planner**
  - Origin/destination search with autocomplete and swap
  - Date/time picker
  - Direct and connecting routes
  - Total travel time, transfer duration indicators, platform info
  - Price hint (mock) and quick route details

- **Train Details**
  - Route timeline with all intermediate stops
  - Arrival/departure times per stop
  - Live train position indicator along the route (progress)
  - Platform info per stop, delay/cancellation status
  - Delay reason when the source provides it (alerts / cause / description), otherwise a localized "Unknown"
  - **Stop map** bottom sheet (button on every board card and on the details screen): vertical route thread with per-stop times, dwell time, platform, delay and passed/current/next/planned states (past trains show every stop as passed, future ones as planned)

### Settings, filters & collector features
- **Settings screen** (bottom navigation):
  - Theme: Light / Dark (OLED) / System default.
  - Design style: **Liquid Glass** (translucent glass cards, soft gradient glows, highlight borders, soft shadows) or **Classic** (the original dense Material 3 look).
  - Language: English / Polski / Русский.
  - About card with the version and build code read from `PackageInfo`, plus a localized changelog.
  - All choices persist in SharedPreferences and are restored on launch; theme and design apply instantly, language changes recreate the activity with the chosen locale.
- **Board personalization** (persisted in settings):
  - Sort by actual (estimated) time or by schedule, toggled right on the board.
  - Train title order: name first ("Kolberg · IC 35128/9") or number first.
  - PKP Intercity grouping (IC/EIC/EIP/EC/TLK as one operator) with an optional split.
  - Visible companies checklist and a per-company limit (none / 3 / 5 / 10 / 20).
- **Full localization**: every UI string lives in `res/values/strings.xml` (English default), `values-ru/strings.xml` and `values-pl/strings.xml` (171 strings + 2 plurals each).
- **Carrier / operator filter** on the board: horizontally scrolling `FilterChip`s (PKP Intercity, Koleje Mazowieckie, SKM, Polregio, WKD) with multi-select and an "All" chip; the list updates instantly.
- **Full-day timetable data**: the local generator produces ~90-100 realistic services per day per board (05:00-23:40) for any date, with delays, cancellations, platform changes and correct past/now/future statuses.
- **Rarity & collector block** for PKP Intercity services (IC, EIC, EIP, TLK):
  - Rarity badge on each train row (Common / Uncommon / Rare / Legendary).
  - Detailed card on the train screen: rarity tier, service frequency, route status (stable / at risk / seasonal) and the collector value of the plastic destination boards (tablice kierunkowe) with an explanation.
  - Driven by an extensible local rule catalogue (`RarityCatalog.kt`) keyed by train number, train name or category.

### Custom smart features (implemented)
- **One-tap favorites & home station** — star stations, set a home station, save favorite routes for one-tap planning.
- **At-the-station mode** — a big live countdown timer to the next departure from the selected station.
- **Smart delay/platform alerts** — in-app alert cards generated on refresh when delays/platforms change (simulated live feed).
- **Offline-ready saved data layer** — a board cache with "last updated" state, plus saved stations/routes held in the repository; the seam is ready for DataStore persistence in production.
- **Android Home Screen widget (Glance)** — `NextDepartureWidget` scaffold showing the next departure for the home station.

## Design / UX
- **Two switchable design styles** (Settings → Design):
  - **Liquid Glass** - ambient mesh-glow background (pearl white + icy blue/indigo orbs in light, graphite black + sapphire/emerald in OLED dark), multi-layer glass cards (vertical refraction gradient, specular gradient border, layered soft shadows) with real frosted blur via Haze on Android 12+ and a matte fallback below, and a floating blurred pill dock for navigation.
  - **Classic** - the original dense Material 3 look, unchanged.
- Sleek, readable, travel-friendly layout with bold time/platform typography and tabular figures for perfectly aligned times.
- Color-coded status system:
  - Emerald: on time
  - Amber: delayed / platform changed
  - Coral/red: cancelled
- Smooth Compose transitions and tab navigation.
- Pull-to-refresh for live updates.
- Swipe a departure row left to quickly save the route.
- Light and dark themes, including an OLED-friendly dark palette, switchable in Settings.
- Material 3 components and dynamic-color ready theme (disabled by default to preserve the custom brand look).
- Matte capsule pills with thin contours for operators, statuses and rarity badges.

## Project structure

```text
app/src/main/java/com/portalpasazera/
  data/                  # models, mock data, repository, settings, rarity catalogue
  ui/
    theme/               # Material 3 color/type/theme
    components/          # reusable UI pieces (status pills, badges, alerts)
    navigation/          # bottom nav + routes
    screens/             # Board, Planner, Train details, Saved, Settings
    AppViewModel.kt      # UI state
  widget/                # Glance home-screen widget
  MainActivity.kt
```

## Mock data
The app ships with realistic sample data:
- Stations: Warszawa Centralna/Zachodnia/Wschodnia, Kraków Główny, Gdańsk Główny, Gdynia, Sopot, Wrocław, Poznań, Katowice, Łódź Fabryczna, etc.
- Carriers: PKP Intercity, POLREGIO, SKM, Koleje Mazowieckie, WKD
- Services: EIP/EIC/IC/TLK/REGIO/KM/SKM examples (Neptun, Tatry, Batory, Silesia, Małopolska, etc.)
- Live states: on-time, delayed, boarding, cancelled, platform changes

## Data source

The board can be fed by a real HTTP schedule API instead of the local demo data:

- By default the app uses the free public Transitous instance (`https://api.transitous.org`, `gtfs` adapter), so a plain build shows real trains when the device has internet. Override with `scheduleApiBaseUrl` / `scheduleApiAdapter` (and optionally token/header) Gradle properties - see `docs/SCHEDULE_API.md`.
- `RemoteScheduleRepository` (OkHttp, timeouts) caches every successful response in the app's files directory and falls back to the last successful cache on network or parse errors.
- The board header and train details show the provenance badge: `LIVE`, `CACHE`, `OFFLINE` or `NO SOURCE`. Demo routes are only shown when no source is configured and are never labelled `LIVE`.
- Debug builds log the resolved stop id, time window, HTTP codes and payload sizes, and the empty board offers a "Copy diagnostics" action plus quick jumps to the Warsaw hub stations and an all-day view.
- An empty `200 OK` never overwrites a non-empty cache.
- The JSON contract (station board + service details) and a sample response live in `docs/SCHEDULE_API.md` and `docs/sample-board-response.json`.
- The Intercity rarity catalogue stays local and only enriches API services by number/name/category.

## Versioning
`appVersionName` / `appVersionCode` live at the top of `app/build.gradle.kts` - bump both for every release.

## Build & run

### Android Studio
1. Open the folder in **Android Studio** (Ladybug+ recommended).
2. Let Gradle sync (Android SDK 35 / JDK 17).
3. Run the `app` configuration on an emulator or device (minSdk 26).

### CLI
The Gradle wrapper is committed (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`):

```bash
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### CI
`.github/workflows/build.yml` builds the debug APK on every push/PR (and manually via **workflow_dispatch**) using JDK 17, Gradle and the Android SDK, then uploads it as a workflow artifact.

## Notes / next steps for production
- Replace `MockData`/`TrainRepository` with a real data source (Portal Pasażera / PKP API or GTFS-RT).
- Persist favorites with DataStore (repository interface already isolates data access).
- Add real push notifications (FCM) for tracked trains/platform changes.
- Add WorkManager refresh for the widget and optional background alerts.
- Add tests (ViewModel unit tests, Compose UI tests) and accessibility pass.

## Stability notes
- All station times, "today" checks and the live board window use Europe/Warsaw (`RailwayClock`), independent of the phone's time zone. Times sent to the MOTIS API are truncated to seconds (fractional seconds made the API return another day).
- Liquid Glass blur runs through Haze and is only enabled on Android 12+ (`SDK_INT >= 31`); older devices get the matte glass surface. The AGSL specular-rim shader (Android 13+) falls back silently if it fails to compile or draw, and glass surfaces use a fixed scrim so the blur can never wash out text contrast. A missing `backgroundColor` in the blur style was fixed, and any exception in the blur pipeline disables it for the rest of the process.
- A launch guard counts starts with Liquid Glass active (`glass_crash_guard` in SharedPreferences). After two consecutive crashes it switches back to the Classic design on the next launch and shows a notice in Settings.
