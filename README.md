# Calendar Engine

**Local calendar workspace / Java 21 / HTTP API**

A Google Calendar-inspired interface backed by a standalone Java server. Month, week and day views share one persistent event model. No frontend framework, account, cloud service or build dependency.

![Request and storage flow](docs/media/architecture.svg)

## Run

Windows: double-click `run.bat`. Linux/macOS: `sh run.sh`. Open **http://127.0.0.1:8781**. Java 21+ is required; `dist/app.jar` is included.

Create events by selecting a day or a time slot. Click an event to edit it or remove it. The sidebar mini-calendar, category switches and search use the same event collection. Overlapping timed events receive separate lanes; all-day events use an exclusive end date. All dates use local wall-clock time without timezone conversion.

## Implementation

| Layer | Source | Responsibility |
|---|---|---|
| Calendar domain | `src/main/java/Main.java` | Interval validation, event CRUD, identifiers |
| HTTP / persistence | `src/main/java/Common.java` | Bounded form decoding, JSON serialization, local origin checks, synchronized atomic file replacement |
| Web client | `src/main/resources/web/` | Responsive calendar, editor, navigation, categories and overlap layout |
| Regression checks | `src/test/java/SmokeTest.java` | Invalid intervals, all-day constraints and persistence |

The backend uses `HttpServer`, `java.time` and NIO. Events are stored in `data/events.tsv`; each field is Base64 encoded to preserve tabs and line breaks, not encrypted. A temporary file is flushed and atomically moved into place before the in-memory collection changes. The store supports up to 10,000 records and is intended for a single running server instance.

## Integration contract

All responses are JSON. Mutating requests use `application/x-www-form-urlencoded`. The HTTP layer is bound to loopback; deployment to a remote server or mobile client requires authentication, TLS, authorization and an explicit origin policy. No Google account synchronization is implemented.

| Method | Route | Fields |
|---|---|---|
| GET | `/api/events` | none |
| POST | `/api/events` | `title`, `start`, `end`, `color`, optional `allDay`, `location`, `description` |
| PUT | `/api/events` | same fields plus `id` |
| DELETE | `/api/events` | `id` |

```sh
curl -X POST http://127.0.0.1:8781/api/events \
  --data-urlencode 'title=Architecture review' \
  --data-urlencode 'start=2026-12-01T09:00' \
  --data-urlencode 'end=2026-12-01T10:00' \
  --data-urlencode 'color=blue'
```

Color values: `blue`, `green`, `red`, `purple`, `yellow`, `teal`. IDs are UUIDs. Success: 200/201; invalid fields: 400; missing ID: 404; capacity limit: 409.

## Verification

`sh test.sh` or `test.bat` rebuilds and runs regression tests with the JDK alone. Eight checks passed on Linux, plus HTTP CRUD, interval rejection, all-day creation and persistence after restart. JavaScript syntax was checked. Browser rendering and Windows execution were not validated in the current environment. GitHub Actions is configured for both operating systems but has not run yet.

## Scope

Single-user local agenda. Recurrence, reminders, invitations, shared calendars, ICS import/export, drag-and-drop and timezone-aware synchronization are not implemented. The layout is inspired by Google Calendar, not a Google product or pixel-verified replica.

## How a calendar event becomes geometry

The month view treats each calendar day as a half-open interval `[midnight, next midnight)`. An event is visible in that cell exactly when `event.start < day.end && event.end > day.start`. The same predicate is shared by the time grid, so an event ending at midnight never appears as an additional all-day entry the following day.

The week/day renderer clips each timed event to the day, sorts by its starting minute and partitions connected overlap groups. Within a group it reuses the first lane whose previous end is at or before the next start. An event's vertical coordinate is `minutes × 0.8 px`; the horizontal width is the reciprocal of the number of lanes in its overlap group. This is an interval layout, not a collision check that rejects appointments.

```text
09:00  ┌────────────┐
       │ Review A   │ ┌────────────┐
09:30  │            │ │ Review B   │
10:00  └────────────┘ │            │
10:30                 └────────────┘
```

The diagram above is illustrative; the actual interactive interface is served by the bundled JAR. Source: [`app.js`](src/main/resources/web/app.js), functions `inDay` and `timeGrid`.

## Event representation

An event has a UUID, title, start/end local date-time, all-day flag, color, location and description. The server limits titles to 180 characters, descriptions to 4,000, and intervals to approximately one year. The `PUT` endpoint replaces the editable fields while preserving the identifier. All-day boundaries must be midnight; the end date is exclusive.

### HTTP integration from a future client

```javascript
// Run from the local application origin; no CORS is enabled.
const response = await fetch('/api/events');
if (!response.ok) throw new Error(`HTTP ${response.status}`);
const events = await response.json();
```

The source has no Google API, account credentials or internet requirement. A native mobile app can reuse the contract after a properly authenticated and TLS-enabled deployment; loopback on a phone is the phone itself, not a desktop server. Local times are not UTC instants, so migrating to multi-timezone users requires an explicit timezone model and migration.

## Failure behavior and data recovery

The service serializes mutations, limits request bodies to 64 KiB, rejects repeated form keys and bounds the record count at 10,000. A failed write does not replace the in-memory collection. Keep a backup of `data/events.tsv` while the server is stopped. A corrupt store is a startup error, not an empty calendar reset. Base64 is an encoding, not encryption. Atomic moves require filesystem support; no multi-process locking or database transaction isolation is claimed.

The documentation graphic is an architecture illustration, not a browser screenshot. The included web assets are the actual UI; no simulated preview is represented as a capture.
