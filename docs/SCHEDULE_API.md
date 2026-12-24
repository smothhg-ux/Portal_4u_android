# Schedule API contract

Portal Pasażera can read live station boards from any HTTP service that
returns the JSON below (your own proxy, a GTFS-RT converter, etc.). The app
already ships a file cache and an explicit data-source badge.

## Configuration

The base URL and adapter are compiled from Gradle properties (no hardcoding in Kotlin):

```bash
./gradlew :app:assembleDebug \
  -PscheduleApiBaseUrl=https://api.example.com \
  -PscheduleApiAdapter=contract-json \
  -PscheduleApiToken=secret-token \
  -PscheduleApiTokenHeader=Authorization \
  -PscheduleApiHeaders="Accept-Language: pl; X-Client: PortalPasazera" \
  -PscheduleApiUserAgent="PortalPasazera/1.2.0 (Android)"
```

| Property | BuildConfig field | Default | Meaning |
|---|---|---|---|
| `scheduleApiBaseUrl` | `SCHEDULE_API_BASE_URL` | `https://api.transitous.org` | API root; pass an empty value to get the local demo board (`NO SOURCE`) |
| `scheduleApiAdapter` | `SCHEDULE_API_ADAPTER` | `gtfs` | Source format: `gtfs` (Transitous/MOTIS) or `contract-json` |
| `scheduleApiToken` | `SCHEDULE_API_TOKEN` | empty | Optional token sent with every request |
| `scheduleApiTokenHeader` | `SCHEDULE_API_TOKEN_HEADER` | `Authorization` | Header used for the token |
| `scheduleApiHeaders` | `SCHEDULE_API_HEADERS` | empty | Extra headers as `Name: value; Name2: value2` |
| `scheduleApiUserAgent` | `SCHEDULE_API_USER_AGENT` | `PortalPasazera/<version> (Android)` | Custom `User-Agent`, if the source requires one |

## Adapters

`RemoteScheduleRepository` is format-agnostic; a `ScheduleAdapter` turns a
request into board entries:

| Adapter id | Class | Target |
|---|---|---|
| `contract-json` | `ContractJsonAdapter` | The JSON contract described below |
| `gtfs` | `GtfsAdapter` | GTFS-based APIs in the MOTIS shape (e.g. Transitous) |

### Ready-made source without your own server

The free public **Transitous** instance (`https://api.transitous.org`,
MOTIS over aggregated GTFS feeds, no API key) is the **default** source, so a
plain `./gradlew :app:assembleDebug` already shows real trains (with internet).
Override it to use something else:

```bash
./gradlew :app:assembleDebug \
  -PscheduleApiBaseUrl=https://api.example.com \
  -PscheduleApiAdapter=contract-json
```

The `gtfs` adapter resolves the station by name
(`/api/v1/geocode?text=...`) and then reads
`/api/v1/stoptimes?stopId=...&n=40&time=...`. Times are converted from UTC to
the device time zone. MOTIS stoptimes do not include the full trip, so the
stop map shows a two-stop summary and the headsign is used as the direction
label for both departures and arrivals. Respect the provider's usage policy.

You can also put the values in `gradle.properties` (never commit real tokens).
Plain HTTP is only allowed for `localhost`, `127.0.0.1` and `10.0.2.2`.

## Data source status

| Badge | Meaning |
|---|---|
| `LIVE` | Fresh response from the API |
| `CACHE` | Network/parse failed; the last successful response from the file cache is shown |
| `OFFLINE` | Configured source unreachable and no cache available |
| `NO SOURCE` | No API URL configured; the local demo board is shown (never labelled LIVE) |

## Endpoints

### Station board

```
GET {baseUrl}/api/v1/stations/{stationId}/board?date=YYYY-MM-DD&direction=departures|arrivals
Accept: application/json
{tokenHeader}: {token}        # optional
```

`stationId` is the app's station id (e.g. `waw-c`); a proxy can map it to its
own ids. `direction` is `departures` or `arrivals`.

Response `200 OK`:

```json
{
  "station": { "id": "waw-c", "name": "Warszawa Centralna", "city": "Warszawa" },
  "date": "2026-12-18",
  "direction": "departures",
  "generatedAt": "2026-12-18T09:10:00Z",
  "services": [ { "...": "see below" } ]
}
```

### Service details (optional enrichment)

```
GET {baseUrl}/api/v1/services/{serviceId}
```

Returns a single service object with the same shape as an item of `services`.

## Service object

```json
{
  "id": "ic-3520-20261218",
  "number": "3520",
  "name": "Tatry",
  "category": "IC",
  "carrier": { "id": "pkp", "name": "PKP Intercity", "shortName": "PKP IC" },
  "origin": { "id": "waw-c", "name": "Warszawa Centralna", "city": "Warszawa" },
  "destination": { "id": "krk", "name": "Kraków Główny", "city": "Kraków" },
  "scheduledTime": "10:20",
  "actualTime": "10:27",
  "platform": "4",
  "platformChanged": true,
  "delayMinutes": 7,
  "status": "DELAYED",
  "via": ["Warszawa Zachodnia", "Częstochowa"],
  "stops": [
    {
      "station": { "id": "waw-c", "name": "Warszawa Centralna", "city": "Warszawa" },
      "scheduledArrival": null,
      "scheduledDeparture": "10:20",
      "actualArrival": null,
      "actualDeparture": "10:27",
      "platform": "4",
      "track": "1",
      "platformChanged": true,
      "distanceKm": 0
    }
  ]
}
```

Rules:

- `number` and `scheduledTime` are required; services without them are skipped.
- `scheduledTime` / `actualTime` / stop times accept `HH:mm`, `HH:mm:ss` or an
  ISO date-time (`2026-12-18T10:20:00Z`).
- `category`: `IC`, `EIC`, `EIP`, `TLK`, `REGIO`, `SKM`, `KM` (unknown → `REGIO`).
- `status`: `ON_TIME`, `DELAYED`, `CANCELLED`, `BOARDING`, `DEPARTED`,
  `ARRIVED`, `DEPARTED_DELAYED`, `ARRIVED_DELAYED` (unknown → `ON_TIME`).
- `stops` is recommended; without it the app synthesizes origin → destination
  stops so the stop map still works.
- `platform` is the platform and `track` the optional track within it
  ("4" + "1" renders as "Pl. 4 · track 1"). Both are free-form strings.
- `via` and `stops` are used by the stop map; `carrier` drives the operator filter.
- Responses that cannot be parsed are never shown as `LIVE`: the repository
  discards them and retries from the last successfully parsed cache
  (`CACHE`), otherwise reports `OFFLINE`.

## Rarity enrichment

The Intercity rarity / plastic-board catalogue (`RarityCatalog.kt`) is local
and is applied on top of whatever the API returns, matched by train number,
train name or category. It never creates or replaces services.

A complete sample response lives in `docs/sample-board-response.json`.
