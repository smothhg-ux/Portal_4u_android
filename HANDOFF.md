# HANDOFF — Portal Pasażera (Android)

Состояние на 20 декабря 2026. Проект собирается в debug APK (JDK 17, Gradle 8.9, Android SDK 35).

## 1. Структура проекта

```
Portal_pasazera/
├── .github/workflows/build.yml        # CI: сборка debug APK
├── app/
│   ├── build.gradle.kts               # версия, BuildConfig источника, зависимости
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/portalpasazera/
│       │   ├── MainActivity.kt
│       │   ├── PortalPasazeraApp.kt
│       │   ├── data/                  # модели, источник, кэш, правила
│       │   ├── ui/                    # ViewModel, тема, компоненты, экраны, навигация
│       │   └── widget/                # Glance-виджет
│       └── res/                      # values (+ru/pl), drawable, mipmap, xml, layout
├── docs/                             # SCHEDULE_API.md, sample-board-response.json
├── gradle/                           # libs.versions.toml + wrapper
├── build.gradle.kts / settings.gradle.kts / gradle.properties
├── gradlew / gradlew.bat
├── README.md
└── HANDOFF.md                        # этот файл
```

`local.properties` (путь к SDK) в архив не включён — его создаёт Android Studio или нужно прописать `sdk.dir=...`.

## 2. Что работает и не должно ломаться

- **`GtfsAdapter`** (`data/GtfsAdapter.kt`) — источник Transitous/MOTIS: geocode по имени станции → stoptimes → в модели. Время запроса усекается до секунд (дробные секунды MOTIS парсит неверно и отдаёт другой день). Время везде в Europe/Warsaw (`RailwayClock`). Поезда следующего дня отбрасываются из текущего табло.
- **`ContractJsonAdapter`** (`data/ContractJsonAdapter.kt`, `data/ScheduleJsonParser.kt`) — собственный JSON-контракт `/api/v1/stations/{id}/board`; детали через `/api/v1/services/{id}`.
- **`RemoteScheduleRepository`** (`data/RemoteScheduleRepository.kt`) — OkHttp с таймаутами, файловый кэш ответов (коммит только после успешного парсинга), fallback на кэш, статусы LIVE / CACHE / OFFLINE / NO SOURCE. Пустой `200 OK` не затирает непустой кэш.
- **Кэш** — `filesDir/schedule_cache`, ключи SHA-256 от URL.
- **Сортировка по эффективному времени** (`CompanyRules.process`) — по факту или по расписанию, тумблер на табло.
- **Группировка PKP Intercity** (IC/EIC/EIP/EC/TLK), разделение категорий, фильтр видимых компаний и лимит на компанию (0/3/5/10/20).
- **`delayReason`** — извлекается в обоих адаптерах (alerts / cause / description), показывается на карточке и в деталях; при отсутствии — «Неизвестно».
- **Переводы EN/RU/PL** — 229 строк + 3 plurals, полный паритет (`values/` = английский по умолчанию, `values-ru/`, `values-pl/`; отдельного `values-en` нет — это осознанно).
- **Карта остановок** (`StopMapSheet`) с пройденными/текущими/будущими остановками (`computeStopStates` имеет JVM-тесты вне репозитория).
- **Настройки**: тема (Light/OLED Dark/System), язык (EN/PL/RU), стиль (Classic/Liquid Glass), crash-guard для Liquid Glass, настройки табло.

## 3. Ключевые UI-файлы

| Файл | Роль |
|---|---|
| `ui/theme/Theme.kt` | Цветовые схемы, палитра редкости/статусов, `PortalTheme` (glass/dark), CompositionLocals |
| `ui/theme/Color.kt` | Базовые цвета бренда и статусов |
| `ui/theme/Type.kt` | Типографика Material 3 |
| `ui/theme/Motion.kt` | Тайминги анимаций (160–220 мс, fastOutSlowIn) |
| `ui/components/Common.kt` | `PortalCard`, `PortalBackground`, пилюли статусов, бейджи, `DataSourceBadge`, `durationText`, `platformTrackLabel` |
| `ui/components/GlassRimShader.kt` | AGSL-шейдер rim/dither (API 33+; сейчас выключен `GlassEffects.RIM_ENABLED`) |
| `ui/components/StopMapSheet.kt` | «Карта остановок» |
| `ui/screens/BoardScreen.kt` | Табло: станция, даты, периоды, фильтры, **карточка поезда** |
| `ui/screens/TrainDetailScreen.kt` | Детали поезда, позиция, редкость, причина задержки, таймлайн |
| `ui/screens/SettingsScreen.kt` | Настройки, changelog, источник данных |
| `ui/screens/PlannerScreen.kt`, `FavoritesScreen.kt` | Планировщик и избранное |
| `ui/navigation/AppNavigation.kt` | Навигация + **нижний док** (floating pill в glass-режиме) |
| `ui/AppViewModel.kt` | Состояние табло, фильтры, источник данных |
| `MainActivity.kt` | Тема, локаль, системные бары, вход в приложение |

## 4. Персистентность и конфигурация

**Важно:** используется **SharedPreferences** (`portal_settings`), а не DataStore, несмотря на упоминания DataStore в ТЗ.

| Ключ | Значение |
|---|---|
| `theme_mode` | `SYSTEM` / `LIGHT` / `DARK` |
| `language` | `en` / `pl` / `ru` |
| `design_style` | `CLASSIC` / `LIQUID_GLASS` |
| `glass_crash_guard` | Счётчик запусков подряд с Liquid Glass (2 → откат на Classic) |
| `glass_crash_notice` | Показывать уведомление об откате |
| `name_first` | Сначала имя поезда |
| `sort_by_actual` | Сортировка по факту |
| `group_intercity` | Группировать PKP Intercity |
| `split_intercity` | Разделять категории PKP IC |
| `visible_companies` | Набор видимых компаний (пусто = все) |
| `company_limit` | Лимит на компанию (0 = без лимита) |

**Gradle-свойства** (`-P...`, `gradle.properties`):

| Свойство | BuildConfig | По умолчанию |
|---|---|---|
| `scheduleApiBaseUrl` | `SCHEDULE_API_BASE_URL` | `https://api.transitous.org` |
| `scheduleApiAdapter` | `SCHEDULE_API_ADAPTER` | `gtfs` |
| `scheduleApiToken` | `SCHEDULE_API_TOKEN` | пусто |
| `scheduleApiTokenHeader` | `SCHEDULE_API_TOKEN_HEADER` | `Authorization` |
| `scheduleApiUserAgent` | `SCHEDULE_API_USER_AGENT` | `PortalPasazera/1.2.0 (Android)` |
| `scheduleApiHeaders` | `SCHEDULE_API_HEADERS` | пусто |

Версия: `appVersionName = "1.2.0"`, `appVersionCode = 3` в `app/build.gradle.kts`. Подробности API-контракта: `docs/SCHEDULE_API.md`.

Команда сборки: `./gradlew :app:assembleDebug` (APK: `app/build/outputs/apk/debug/app-debug.apk`).

## 5. Известные баги и ограничения

- Пользователь сообщал о «молочном» фоне карточек/навбара в Liquid Glass. Воспроизвести не удалось; сейчас карточки `#13191E` (94% непрозрачности), AGSL rim выключен, Haze-blur включён. Визуально на устройстве не проверялось.
- Приложение **не проверялось на экране**: верификация только компиляцией и JVM-тестами (данные, сортировка, группировка, лимиты, кэш, остановки).
- Home-screen виджет использует локальные демо-данные, а не API.
- Планировщик маршрутов работает на локальных демо-соединениях, не на API.
- Для прибытий (MOTIS) направление подписывается headsign'ом — исходная станция в ответе отсутствует.
- Остановки поездов MOTIS на табло — 2-stop summary; полный список подгружается в деталях через `/api/v1/trip`.
- В репозитории нет unit-тестов (проверки выполнялись вне дерева, на JVM); CI собирает только APK.
- Крайний случай полуночи: окно «Сейчас» после 22:00 подтягивает начало следующего дня, остальное — навигацией по датам.
