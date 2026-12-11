# FlightTracker

[![CI](https://github.com/Walker7071/FlightTracker/actions/workflows/ci.yml/badge.svg)](https://github.com/Walker7071/FlightTracker/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-6DB33F)
![React](https://img.shields.io/badge/React-19-61DAFB)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791)

A full-stack flight price tracker. Search a route and a date, see how the price has moved, and set a **price alert**:
tell the app *"Warsaw → Lisbon on 10 Jan, tell me when it costs 500 PLN or less"* and it will watch the route in the
background, then notify you **live in the browser and by e-mail** the moment the price reaches your limit.

![FlightTracker](docs/screenshot.png)

## Features

- **Search and compare**: autocomplete over 90+ airports, offers sorted by price, stops and airline.
- **Price history chart** with the 30-day median and your alert limit drawn on it.
- **"Is this a good price?"**: the current fare is compared with the 30-day median and labelled *good*, *typical* or *pricey*.
- **Price alerts**: per route and date, with suggested limits (−5 %, −10 %, −20 %, 30-day low). Edit, pause, resume, delete.
- **Background monitor**: a scheduled job re-checks every watched route and records the history. A route watched by
  ten users is requested **once**, which keeps provider quota usage low.
- **Smart notifications**: you are told once when the price falls to your limit, again only if it falls *further*, and
  the alert re-arms after the price rises above the limit again. No spam.
- **Live updates** over Server-Sent Events: the chart and the notification bell update without a page refresh.
- **Accounts** with JWT authentication, BCrypt password hashing and per-user data isolation.
- **Pluggable price sources** behind one interface (see below) and a **legal-by-design** data policy.
- Rate limiting on search and login, input validation, Actuator health and metrics, Flyway migrations.

## Where do the prices come from?

The app deliberately does **not** scrape airline or comparison websites; that violates their terms of service. Prices
come through a small interface, `FlightPriceProvider`, so the data source can be swapped without touching the rest:

| Provider | `PRICE_PROVIDER` | Data | Notes |
|---|---|---|---|
| `SimulatedPriceProvider` | `simulated` (default) | Generated | Realistic, deterministic curves (distance, weekday, days-to-departure, waves, occasional dips). Used for the demo, development and tests. Airline names are fictional. |
| `TravelpayoutsPriceProvider` | `travelpayouts` | Real, cached | [Aviasales Data API](https://support.travelpayouts.com/hc/en-us/articles/203956163) of Travelpayouts. Returns the cheapest fares found by Aviasales users in the last 48 hours, so it is recent but **not live airline inventory**. Needs a free partner account and token; its terms apply. Booking links open Aviasales and carry your optional affiliate marker. |

Why so? The big GDS-style APIs are closed or paid (Amadeus Self-Service was discontinued, Kiwi Tequila is invite-only),
and unofficial airline endpoints are against the terms of service. The honest, free and legal option for real fares is
cached data from an affiliate programme. The architecture keeps that decision in one class.

To use real prices, register at Travelpayouts, then set `PRICE_PROVIDER=travelpayouts` and `TRAVELPAYOUTS_TOKEN=...`
(see [Configuration](#configuration)). Check the current limits and terms on their site first.

## Architecture

```mermaid
flowchart LR
    Browser["React + TypeScript SPA"] -- "REST + SSE" --> Nginx
    Nginx -- "/api" --> API["Spring Boot API"]
    API --> DB[("PostgreSQL")]
    API --> Provider{{"FlightPriceProvider"}}
    Provider --> Sim["Simulated"]
    Provider --> TP["Aviasales Data API"]
    Monitor["PriceMonitor (@Scheduled)"] --> API
    API -- "alert fired" --> Channels{{"NotificationChannel"}}
    Channels --> SSE["Live (SSE)"]
    Channels --> Mail["E-mail (SMTP)"]
```

```
backend/   Spring Boot 4, Java 21
  airport/        airport directory + search (diacritics-insensitive)
  provider/       FlightPriceProvider, simulated and Travelpayouts implementations
  price/          search, cache, price history, "good price" insight
  alert/          alert CRUD, AlertEvaluator (notify / re-arm rules)
  monitor/        scheduled price checks, Micrometer counters
  notification/   stored notifications + channels (SSE, e-mail)
  stream/         Server-Sent Events hub
  auth/           registration, login, JWT filter
  common/         error handling, rate limiter
frontend/  React 19, TypeScript, Vite, Recharts
```

Design decisions worth a look:

- **Adapter pattern for data sources**: nothing outside `provider/` knows where prices come from.
- **Observer-style channels**: a new notification channel (Telegram, Discord, push) is one class implementing `NotificationChannel`.
- **One request per route**: the monitor collapses all alerts on the same route and date into a single provider call and short-lived cache.
- **Pure decision logic**: `AlertEvaluator` is a stateless function (`NONE`/`NOTIFY`/`REARM`) with its own unit tests.
- **SSE with bearer auth**: the browser's `EventSource` cannot send an `Authorization` header, so the client reads the stream with `fetch`, parses events itself and reconnects automatically.
- **History seeding**: a route searched for the first time gets a back-filled history from the provider when it can, so the chart is useful immediately.

## Quick start

Requires Docker.

```bash
git clone https://github.com/Walker7071/FlightTracker.git
cd FlightTracker
docker compose up --build
```

| What | URL |
|---|---|
| App | http://localhost:3000 |
| API health | http://localhost:8080/actuator/health |
| Mailpit (catches alert e-mails) | http://localhost:8025 |

Create an account, open a route, set a high price limit and you will get a live notification and an e-mail in Mailpit
immediately. Set a low limit and the background monitor will fire it when the (simulated) price dips.

### Run for development

```bash
# backend (needs a PostgreSQL, e.g. the compose "db" service)
docker compose up -d db
cd backend && mvn spring-boot:run        # http://localhost:8080

# frontend (proxies /api to :8080)
cd frontend && npm ci && npm run dev     # http://localhost:5173
```

## Configuration

All settings are environment variables; copy `.env.example` to `.env` for Docker Compose.

| Variable | Default | Purpose |
|---|---|---|
| `PRICE_PROVIDER` | `simulated` | `simulated` or `travelpayouts` |
| `CURRENCY` | `PLN` | Currency of prices and alerts |
| `TRAVELPAYOUTS_TOKEN` | – | Aviasales Data API token (never commit it) |
| `TRAVELPAYOUTS_MARKER` | – | Optional affiliate marker appended to booking links |
| `JWT_SECRET` | random per start | Base64 key, ≥ 256 bit (`openssl rand -base64 32`). Set it in production, otherwise users must sign in again after each restart |
| `MONITOR_INTERVAL_SECONDS` | `900` | How often watched routes are re-checked |
| `PRICE_CACHE_TTL_SECONDS` | `300` | How long a search result is cached |
| `MAIL_ENABLED`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` | off | SMTP for alert e-mails |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | local Postgres | Database connection |

## API overview

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/airports?q=` | – | Airport autocomplete |
| GET | `/api/flights/search?origin=&destination=&date=` | – | Offers + price insight |
| GET | `/api/prices/history?origin=&destination=&date=&days=` | – | Price history points |
| POST | `/api/auth/register`, `/api/auth/login` | – | Returns a JWT |
| GET | `/api/auth/me` | ✔ | Current user |
| GET/POST | `/api/alerts` | ✔ | List / create alerts |
| PATCH/DELETE | `/api/alerts/{id}` | ✔ | Change limit, pause/resume, delete |
| GET | `/api/notifications` | ✔ | Latest notifications + unread count |
| POST | `/api/notifications/{id}/read`, `/read-all` | ✔ | Mark as read |
| GET | `/api/stream` | ✔ | SSE: `price` and `notification` events |

## Testing

```bash
cd backend && mvn verify        # 27 tests: alert rules, providers (HTTP mocked), airports, full API flow on H2
cd frontend && npm test         # formatting helpers and the SSE parser
```

The integration test registers users, runs searches, creates alerts, runs the monitor and checks isolation between
users, validation and authentication. The Travelpayouts client is tested against a mocked HTTP server, so no network
or token is needed. CI (GitHub Actions) builds and tests both parts and the Docker images.

## Roadmap

- Flexible dates: cheapest-day calendar for a month
- Return trips and multi-city
- More channels: Telegram, Discord, web push
- Testcontainers-based tests against a real PostgreSQL
- Deployment: frontend on Vercel, backend on Render with a managed PostgreSQL
