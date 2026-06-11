# RDAS — API Reference

> **Base URL:** `http://localhost:8080/api/v1`
> **Content-Type:** `application/json`
> **Error format:** `application/problem+json` (RFC 7807)
>
> Interactive docs are available when the service is running:
> - Swagger UI → `http://localhost:8080/swagger-ui.html`
> - OpenAPI spec → `http://localhost:8080/v3/api-docs`

---

## Table of Contents

1. [Response Format](#1-response-format)
2. [Pagination & Sorting](#2-pagination--sorting)
3. [Endpoints](#3-endpoints)
   - [Search Countries](#31-get-apiv1countries--search)
   - [Country Detail](#32-get-apiv1countriesisocodedetail)
   - [Currency Peers](#33-get-apiv1countriesisocodecurrency-peers)
   - [Reference Lists](#34-get-apiv1continents--currencies--languages)
   - [Admin Refresh](#35-post-apiv1adminrefresh)
4. [Operational Endpoints](#4-operational-endpoints)
5. [Error Handling](#5-error-handling)

---

## 1. Response Format

All endpoints return a consistent envelope so clients always know the shape of the response and
how fresh the data is.

### Single resource

```json
{
  "data": { "..." },
  "meta": {
    "dataAsOf": "2026-06-11T08:00:00Z",
    "stale": false
  }
}
```

### Paginated collection

```json
{
  "content": [ { "..." } ],
  "page": {
    "number": 0,
    "size": 20,
    "totalElements": 240,
    "totalPages": 12,
    "first": true,
    "last": false,
    "sort": "name: ASC"
  },
  "meta": {
    "dataAsOf": "2026-06-11T08:00:00Z",
    "stale": false
  }
}
```

### The `meta` block

| Field | Type | Description |
|---|---|---|
| `dataAsOf` | ISO-8601 timestamp | When the in-memory snapshot was last successfully refreshed from the upstream SOAP service |
| `stale` | boolean | `true` when the snapshot is older than the configured staleness threshold (default 26 h). Data is still served — clients should treat stale data as advisory, not an error |

> **Every response — including error responses during outages — includes this block.** Consuming
> applications can use `stale: true` to show a freshness warning rather than treating it as a failure.

---

## 2. Pagination & Sorting

All list endpoints accept standard pagination and sorting query parameters.

### Pagination parameters

| Parameter | Default | Maximum | Description |
|---|---|---|---|
| `page` | `0` | — | Page number, zero-indexed |
| `size` | `20` | `100` | Number of results per page |

### Sorting parameters

| Parameter | Example | Description |
|---|---|---|
| `sort` | `sort=name,asc` | Sort field and direction. Repeatable for multi-field sort |

**Allowed sort fields:** `name` · `isoCode` · `capitalCity` · `continentName` · `currencyCode`

Requesting an unlisted sort field returns **HTTP 400** immediately. This is intentional — it
prevents accidental exposure of internal field names.

**Multi-field sort example:**
```
GET /api/v1/countries?sort=continentName,asc&sort=name,asc
```

---

## 3. Endpoints

---

### 3.1 `GET /api/v1/countries` — Search

Search, filter, sort, and paginate all countries. All filters are optional and combine with **AND**.
Returns a **summary** projection of each matching country.

#### Query parameters

| Parameter | Type | Constraint | Description |
|---|---|---|---|
| `name` | string | max 100 chars | Partial, case-insensitive match on country name. `"ken"` matches `"Kenya"` |
| `continent` | string | max 50 chars | Filter by continent **code** (`AF`) or **name** (`Africa`) — both accepted |
| `currency` | string | max 10 chars | Filter by currency ISO code (`KES`, `EUR`, `USD`) |
| `language` | string | max 50 chars | Filter by language **code** (`sw`) or **name** (`Swahili`) — both accepted |
| `page` | integer | ≥ 0 | Page number (default `0`) |
| `size` | integer | 1 – 100 | Page size (default `20`) |
| `sort` | string | see §2 | Sort field and direction |

#### Example request

```bash
curl "http://localhost:8080/api/v1/countries?continent=Africa&sort=name,asc&size=5"
```

#### Example response

```json
{
  "content": [
    {
      "isoCode": "KE",
      "name": "Kenya",
      "capitalCity": "Nairobi",
      "continentName": "Africa",
      "currencyCode": "KES",
      "flagUrl": "http://www.oorsprong.org/WebSamples.CountryInfo/Flags/Kenya.jpg"
    }
  ],
  "page": {
    "number": 0,
    "size": 5,
    "totalElements": 3,
    "totalPages": 1,
    "first": true,
    "last": true,
    "sort": "name: ASC"
  },
  "meta": {
    "dataAsOf": "2026-06-11T08:00:00Z",
    "stale": false
  }
}
```

---

### 3.2 `GET /api/v1/countries/{isoCode}` — Detail

Returns the full detail record for a single country.

#### Path parameter

| Parameter | Format | Example |
|---|---|---|
| `isoCode` | 2–3 letter alphabetic (`^[A-Za-z]{2,3}$`) | `KE`, `USA` |

Returns **HTTP 404** if no country matches the ISO code.

#### Example request

```bash
curl "http://localhost:8080/api/v1/countries/KE"
```

#### Example response

```json
{
  "data": {
    "isoCode": "KE",
    "name": "Kenya",
    "capitalCity": "Nairobi",
    "phoneCode": "+254",
    "continentCode": "AF",
    "continentName": "Africa",
    "currencyCode": "KES",
    "currencyName": "Kenyan Shilling",
    "languages": [
      { "isoCode": "sw", "name": "Swahili" },
      { "isoCode": "en", "name": "English" }
    ],
    "flagUrl": "http://www.oorsprong.org/WebSamples.CountryInfo/Flags/Kenya.jpg"
  },
  "meta": {
    "dataAsOf": "2026-06-11T08:00:00Z",
    "stale": false
  }
}
```

---

### 3.3 `GET /api/v1/countries/{isoCode}/currency-peers`

Returns a paginated list of **other countries that share the same currency** as the given country.
The requested country itself is excluded from the results.

#### Path parameter

| Parameter | Format | Example |
|---|---|---|
| `isoCode` | 2–3 letter alphabetic | `FR` (France, EUR → returns other EUR countries) |

Supports the same `page`, `size`, and `sort` parameters as the search endpoint.
Returns **HTTP 404** if the ISO code is unknown.

#### Example request

```bash
curl "http://localhost:8080/api/v1/countries/FR/currency-peers"
```

#### Example response

```json
{
  "content": [
    {
      "isoCode": "DE",
      "name": "Germany",
      "capitalCity": "Berlin",
      "continentName": "Europe",
      "currencyCode": "EUR",
      "flagUrl": "http://..."
    }
  ],
  "page": {
    "number": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1,
    "first": true,
    "last": true,
    "sort": "name: ASC"
  },
  "meta": {
    "dataAsOf": "2026-06-11T08:00:00Z",
    "stale": false
  }
}
```

---

### 3.4 `GET /api/v1/continents` · `GET /api/v1/currencies` · `GET /api/v1/languages`

Returns distinct reference lists derived from the current dataset. Designed for populating filter
dropdowns in client applications.

| Endpoint | Returns |
|---|---|
| `GET /api/v1/continents` | All continents present in the dataset (`code` + `name`) |
| `GET /api/v1/currencies` | All currencies present in the dataset (`isoCode` + `name`) |
| `GET /api/v1/languages` | All languages present in the dataset (`isoCode` + `name`), sorted by name |

Each endpoint returns a single-resource envelope wrapping an array.

#### Example request

```bash
curl "http://localhost:8080/api/v1/currencies"
```

#### Example response

```json
{
  "data": [
    { "isoCode": "EUR", "name": "Euro" },
    { "isoCode": "GBP", "name": "British Pound" },
    { "isoCode": "KES", "name": "Kenyan Shilling" }
  ],
  "meta": {
    "dataAsOf": "2026-06-11T08:00:00Z",
    "stale": false
  }
}
```

---

### 3.5 `POST /api/v1/admin/refresh`

Forces an immediate out-of-band refresh of the reference data snapshot from the upstream SOAP
service. Under normal operation the snapshot refreshes automatically on a schedule (default: every
24 hours). Use this endpoint to pull in changes immediately without waiting for the next cycle.

**Authentication required:** include the `X-Admin-Api-Key` header.

```bash
curl -X POST http://localhost:8080/api/v1/admin/refresh \
     -H "X-Admin-Api-Key: changeme-local-dev"
```

#### Response

```json
{
  "status": "REFRESHED",
  "countries": 240,
  "dataAsOf": "2026-06-11T09:15:00Z"
}
```

#### Status values

| Status | Meaning |
|---|---|
| `REFRESHED` | This instance fetched fresh data from SOAP and swapped the snapshot |
| `ADOPTED` | Another instance already refreshed; this instance adopted its shared Redis snapshot |
| `SKIPPED` | The existing snapshot is fresh enough; no action taken |
| `FAILED` | The upstream SOAP call failed. **The previous snapshot is retained** — no data is lost |

> A `FAILED` status does not lose existing data. The service keeps serving the last good snapshot
> and logs the error for investigation.

---

## 4. Operational Endpoints

These endpoints are served by Spring Boot Actuator and are not part of the business API.

### Health probes

| Endpoint | HTTP | Purpose |
|---|---|---|
| `/actuator/health/liveness` | GET | Process is alive. Fails only if the JVM is wedged. **Does not depend on SOAP or Redis** — an upstream outage never triggers a pod restart |
| `/actuator/health/readiness` | GET | Snapshot is loaded and the pod can serve traffic. Fails on cold start until the first snapshot is warm |
| `/actuator/health` | GET | Full health detail including circuit-breaker state and the `referenceData` contributor |

**Example — readiness check:**
```bash
curl http://localhost:8080/actuator/health/readiness
```
```json
{
  "status": "UP",
  "components": {
    "referenceData": {
      "status": "UP",
      "details": { "dataAsOf": "2026-06-11T08:00:00Z", "stale": false, "countries": 240 }
    }
  }
}
```

### Metrics

| Endpoint | Purpose |
|---|---|
| `/actuator/prometheus` | Prometheus scrape endpoint |
| `/actuator/metrics` | All available metric names |

**Key custom metrics:**

| Metric | Description |
|---|---|
| `rdas.snapshot.age.seconds` | Seconds since the last successful snapshot refresh. **The primary SLI** — alert on this |
| `rdas.snapshot.countries` | Number of countries in the current snapshot |
| `rdas.soap.refresh` | Timer/counter for refresh attempts, tagged with `result` (`success` / `failure`) |

---

## 5. Error Handling

All errors follow **RFC 7807** and are returned as `application/problem+json`.

### Error response shape

```json
{
  "type": "urn:rdas:problem:country-not-found",
  "title": "Country not found",
  "status": 404,
  "detail": "No country found for ISO code 'ZZ'",
  "timestamp": "2026-06-11T09:20:00Z"
}
```

| Field | Description |
|---|---|
| `type` | Stable URN identifying the error class. Safe to switch on in client code |
| `title` | Short human-readable summary |
| `status` | HTTP status code (mirrors the response status) |
| `detail` | Specific description of what went wrong |
| `timestamp` | When the error occurred (ISO-8601) |

### Error catalogue

| HTTP Status | `type` URN | Trigger |
|---|---|---|
| `400 Bad Request` | `urn:rdas:problem:validation-failed` | Missing or invalid query parameter (e.g. `size=-1`) |
| `400 Bad Request` | `urn:rdas:problem:invalid-request` | Unsupported sort field |
| `400 Bad Request` | `urn:rdas:problem:type-mismatch` | Wrong parameter type (e.g. `page=abc`) |
| `401 Unauthorized` | `urn:rdas:problem:unauthorized` | Missing or invalid `X-Admin-Api-Key` header |
| `404 Not Found` | `urn:rdas:problem:country-not-found` | ISO code does not match any known country |
| `503 Service Unavailable` | `urn:rdas:problem:reference-data-unavailable` | No snapshot available — cold start during an upstream outage. Includes a `Retry-After` header |
| `500 Internal Server Error` | `urn:rdas:problem:internal-error` | Unexpected error. Detail is **never exposed** to the client; the full stack trace is logged with the correlation ID |

### Correlation IDs

Every request and response carries an `X-Correlation-Id` header.

- If the client sends `X-Correlation-Id`, RDAS uses it unchanged.
- If absent, RDAS generates a UUID.
- The header is echoed back on the response.
- Every log line for that request includes the correlation ID, making it straightforward to trace a
  single request across multiple pods.

```bash
curl -H "X-Correlation-Id: my-trace-123" http://localhost:8080/api/v1/countries/KE
# Response will include: X-Correlation-Id: my-trace-123
```
