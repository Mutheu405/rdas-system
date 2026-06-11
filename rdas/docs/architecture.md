# RDAS - Architecture & Design

> Reference Data Aggregation Service: a REST/JSON service that is the single source of truth
> for country reference data, internally sourced from the CountryInfo SOAP service.

![Architecture](architecture-diagram.svg)

---

## Part 1 - Solution Design

### The core insight

Country / currency / language data is **slowly-changing reference data**, not transactional data.
A naive design proxies each REST request to one or more SOAP calls. That is the wrong shape: it
couples our availability and latency to a flaky third party, multiplies our traffic against a
hard 100 req/min provider limit, and re-fetches data that effectively never changes within a day.

RDAS inverts the flow. Instead of *pulling on read*, it **pulls the whole dataset on a schedule**
and serves every read from an in-memory snapshot:

- The WSDL exposes `FullCountryInfoAllCountries`, which returns the **entire** dataset (~240
  countries with currency, continent, phone code, flag and languages) in **one** call.
- A refresh cycle is therefore **3 bulk SOAP calls** total - `FullCountryInfoAllCountries`,
  `ListOfContinentsByName`, `ListOfCurrenciesByName` - run on startup and then on a schedule
  (default once per 24h).
- The result is assembled into an **immutable, indexed snapshot** held in an `AtomicReference`.
  Every search / filter / detail / currency-peer query is answered from this snapshot in memory.

This single decision is what makes every other requirement easy: the provider rate limit becomes
a non-issue, latency is RAM-speed, and an upstream outage is invisible to clients.

### Layers (hexagonal-ish)

| Layer | Responsibility | Key types |
|-------|----------------|-----------|
| `api` | HTTP, validation, DTO mapping, RFC 7807 errors | `*Controller`, `CountryMapper`, `GlobalExceptionHandler` |
| `application` | Use cases over the snapshot; refresh orchestration | `CountryQueryService`, `ReferenceDataService`, `ReferenceDataRefreshService` |
| `domain/model` | Immutable business records | `Country`, `Currency`, `Continent`, `Language`, `ReferenceDataSnapshot` |
| `soap` | Anti-corruption layer to the upstream | `CountryInfoSoapClient`, JAXB `T*` DTOs |
| `infrastructure` | Pluggable adapters (Redis store + lock, no-op fallbacks) | `SnapshotStore`, `DistributedLock` ports + impls |

The `soap` package is a true anti-corruption layer: ugly upstream shapes (`sISOCode`,
`tCountryInfo`, wrapper elements) never escape it. Everything above the SOAP client speaks the
clean domain model.

### Read path vs refresh path

The two paths are deliberately separated:

- **Read path (hot):** controller -> `CountryQueryService` -> in-memory snapshot. No I/O, no SOAP,
  no network. Derived results (currency peers, reference lists) are memoized in Caffeine.
- **Refresh path (cold):** scheduler / startup / admin -> `ReferenceDataRefreshService` -> SOAP ->
  assemble -> atomic swap. This is the **only** code that touches SOAP, guarded by Resilience4j.

### Why the snapshot is immutable + atomically swapped

Readers never lock. A refresh builds a brand-new snapshot off to the side and swaps the
`AtomicReference` in one assignment. In-flight requests finish against the old snapshot; new
requests see the new one. No partially-updated state is ever observable.

---

## Part 2 - API Design

The full API reference (all endpoints, parameters, request/response examples, error codes) is in
[`api.md`](api.md). The design decisions are documented here.

### Endpoint surface

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/api/v1/countries` | search with name / continent / currency / language filters, pagination, sorting |
| GET | `/api/v1/countries/{isoCode}` | full detail for one country |
| GET | `/api/v1/countries/{isoCode}/currency-peers` | countries sharing the same currency |
| GET | `/api/v1/continents` | distinct continent list (for filter dropdowns) |
| GET | `/api/v1/currencies` | distinct currency list (for filter dropdowns) |
| GET | `/api/v1/languages` | distinct language list (for filter dropdowns) |
| POST | `/api/v1/admin/refresh` | out-of-band snapshot refresh (protected) |

### Key design decisions

- **Versioned base path `/api/v1`** — isolates future breaking changes behind a new version segment
  without forcing all consumers to migrate at once.
- **Two projections on countries** — a compact `CountrySummaryResponse` for list endpoints (less
  wire payload, faster client rendering) and a full `CountryDetailResponse` for the detail endpoint.
  Clients never need a second call to get the data shown in a list.
- **Filters combine with AND** — all four filter dimensions are optional and stack. A request with
  `continent=Africa&currency=KES` returns only Kenyan-shilling countries in Africa.
- **Continent and language filters accept code or name** — `continent=AF` and `continent=Africa`
  are equivalent, so clients can use whichever form is natural without a prior lookup.
- **Sort field allow-list** — `name`, `isoCode`, `capitalCity`, `continentName`, `currencyCode`.
  Any other value returns 400. This is a deliberate guard: open-ended sort-by-property would expose
  internal field names and risk injection if the sort were ever evaluated differently.
- **`meta` block on every response** (`dataAsOf`, `stale`) — clients always know how fresh the
  data is. This is what makes graceful degradation honest: a stale 200 is explicitly labelled, not
  silently served as if it were live.
- **RFC 7807 `application/problem+json` errors** with stable `type` URNs — machine-readable error
  types that consuming applications can switch on without parsing human-readable strings.
- **`X-Correlation-Id` propagation** — generated on ingress if absent, echoed on response, written
  to MDC so every log line for a request shares the same id across pods.

---

## Part 3 - Data Processing Challenge (100 req/min limit)

**Question: how do you reduce SOAP traffic, what do you cache, and what is the expiration /
refresh strategy?**

**Reduce traffic.** Because the snapshot model fetches the whole dataset in bulk, RDAS makes
**~3 SOAP calls per refresh interval regardless of incoming traffic**. At the default 24h
interval that is 3 calls/day against a budget of 144,000/day (100/min). We are at ~0.002% of the
limit, so client traffic and provider limits are fully decoupled. A million REST requests still
cost zero additional SOAP calls.

**What to cache.**
- **L1 - the full materialized snapshot in memory** (`AtomicReference<ReferenceDataSnapshot>`):
  the authoritative copy every read is served from, indexed by ISO code for O(1) lookup.
- **Derived results in Caffeine**: currency-peer groups and the distinct
  continent/currency/language lists - pure functions of the snapshot, memoized and evicted on
  every refresh.
- **L2 - Redis (optional)**: the serialized snapshot shared across instances, so a newly-started
  or scaled-out pod can adopt a warm snapshot instead of hitting SOAP.

**Expiration / refresh strategy.**
- **Scheduled full refresh** on a fixed delay (default 24h) - appropriate because country data
  changes rarely; tune lower if needed.
- **Startup warm-up**: adopt a shared (Redis) snapshot if present, then attempt a refresh, so a
  cold instance serves traffic almost immediately.
- **TTL as a safety net, not the primary mechanism**: Caffeine entries have a 1h TTL; the Redis
  snapshot has a longer TTL (48h) so it survives a missed refresh window. Primary eviction of
  derived caches is explicit, on successful refresh.
- **Single-flight refresh**: a distributed lock ensures only one instance calls SOAP per cycle;
  the others adopt the shared result. This keeps SOAP traffic flat as you scale horizontally.
- **Staleness signalling**: snapshots older than `stale-after` (26h) are still served but flagged
  `stale=true` in every response `meta`.

---

## Part 4 - Resilience Challenge (SOAP down for 6 hours)

**Question: behaviour, UX, fallback and monitoring during an extended upstream outage.**

**Behaviour.** Reads are completely unaffected - they never touch SOAP. The service keeps serving
the last good in-memory snapshot. Only the *refresh path* is exposed to the outage, and it is
wrapped in:
- **Retry** (3 attempts, exponential backoff) for transient blips;
- a **Circuit Breaker** (`countryInfoSoap`) that opens after a sustained failure rate, so we stop
  hammering a dead provider and fail fast on the refresh path;
- a **fallback** that abandons the refresh and **retains the existing snapshot** rather than
  letting an exception clear good data.

So a 6-hour outage simply means the data ages by 6 hours. With a 24h refresh interval the snapshot
likely isn't even stale yet.

**UX.** Clients keep getting 200s with correct data and `meta.stale` telling them how old it is.
If RDAS is started cold *during* an outage with no Redis snapshot to adopt, reads return
**503 + `Retry-After`** via `ReferenceDataUnavailableException` - an honest "not ready yet" rather
than a confusing empty 200.

**Fallback hierarchy on refresh failure:** in-memory snapshot -> shared Redis snapshot -> (only if
both absent) 503. Existing data is never discarded because of an upstream failure.

**Monitoring.**
- `referenceData` health indicator -> drives the Kubernetes **readiness** probe (DOWN when no
  snapshot, so a useless pod is pulled from the LB) while **liveness** stays UP (no pointless
  restarts during an upstream outage).
- Circuit-breaker state is exported as a health indicator + Prometheus metric.
- Custom metrics: `rdas.snapshot.age.seconds`, `rdas.snapshot.countries`, and the
  `rdas.soap.refresh` timer/counter (success vs failure). **Alert on snapshot age**, not on
  individual SOAP errors - age is the user-facing SLI; transient errors are expected and absorbed.

---

## Part 6 - Engineering Discussion

### Q1 - Provider limit drops from 100 to 10 req/min

Essentially **no change required**. The architecture already uses ~3 calls per refresh interval,
which is comfortably under 10/min. The single-flight distributed lock guarantees that horizontal
scaling does not multiply SOAP calls. If we wanted extra headroom we'd (a) stagger the 3 calls a
few seconds apart, and (b) lengthen the refresh interval - both config-only. This is the payoff of
the bulk-snapshot decision: the provider limit is decoupled from both our traffic *and* our
replica count.

### Q2 - Scale to 20M requests/day (~230 req/s avg, higher peaks)

Reads are in-memory and embarrassingly parallel, so this is mostly a horizontal-scaling exercise:

- **Stateless replicas behind the HPA** (CPU + optionally request-rate). Each pod holds its own
  copy of a ~240-row dataset - a few MB - so per-pod memory is trivial.
- **Redis L2 stays flat**: more replicas still means one SOAP refresh per interval (single-flight
  lock); new pods adopt the shared snapshot on startup. SOAP traffic is independent of scale.
- **Edge/CDN caching**: responses are effectively immutable between refreshes, so `Cache-Control`
  + `ETag` lets a CDN absorb the bulk of 20M/day; pair with the `dataAsOf` meta for validation.
- **Right-size pagination**: enforce `max-page-size`, prefer compact summary projections on list
  endpoints (already the case).
- 20M/day is ~230 req/s average; even at 10x peak a handful of pods each doing in-memory
  filtering handles it. The bottleneck would be JSON serialization/GC, addressed by replicas and
  CDN offload - never the upstream.

### Q3 - One more week of improvements

Prioritised by value:

1. **Persisted snapshot + delta auditing** - keep the last N snapshots (Redis/object storage) to
   diff what changed between refreshes and enable instant rollback to a known-good dataset.
2. **Search quality** - typo-tolerant / accent-insensitive name search and a `fields=` projection
   parameter; consider a small Lucene index if search requirements grow.
3. **Security hardening** - the `/admin` endpoint is currently protected by a shared API key
   (`X-Admin-Api-Key`). Replace with short-lived JWT tokens scoped to `ROLE_ADMIN` so credentials
   rotate without a redeployment. Add per-client API keys + rate limiting at the edge and request
   quotas to prevent a single consumer from monopolising the service.
4. **Contract & resilience testing** - schema/contract tests against a recorded upstream WSDL in
   CI; chaos tests that kill SOAP and Redis to assert graceful degradation; load tests to validate
   the 20M/day story with real numbers.
5. **Richer observability** - Grafana dashboard + alert rules (snapshot age SLO, breaker state,
   refresh duration), distributed tracing across the refresh path.
6. **Push-based freshness** - if the provider ever offers webhooks/events, trigger refresh on
   change instead of polling, cutting staleness to near-zero.

---

## Key trade-offs (explicit)

| Decision | Why | Trade-off accepted |
|----------|-----|--------------------|
| Snapshot-on-schedule, not proxy-on-read | Decouples us from a flaky, rate-limited upstream | Data is eventually-consistent up to the refresh interval |
| In-memory as source of truth | RAM-speed reads, trivial scaling | Each pod holds a full copy (fine at this data size) |
| Redis optional, no-op fallback | Runs anywhere for grading; scales when needed | Without Redis, each pod refreshes independently |
| Immutable snapshot + atomic swap | Lock-free reads, no torn state | Brief double memory during a swap |
| Bulk fetch all countries | 3 calls/refresh vs 240+ | Pulls some data clients may never request |

