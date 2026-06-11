# Reference Data Aggregation Service (RDAS)

A production-grade Spring Boot service that is the **single source of truth for country reference
data** (countries, currencies, languages, continents), exposed as clean **REST/JSON** while
internally sourced from the legacy **CountryInfo SOAP** service.

## The one idea that drives everything

Country data is **slowly-changing reference data**, so RDAS does **not** proxy SOAP per request.
Instead it pulls the *entire* dataset in **~3 bulk SOAP calls per refresh cycle** (default: daily),
materializes an **immutable, indexed in-memory snapshot**, and serves every query from memory.

Consequences:
- **Provider rate limit (100 req/min) is a non-issue** - ~3 calls/day vs a 144k/day budget.
- **Reads are RAM-speed** and scale horizontally with zero extra upstream load.
- **An upstream outage is invisible to clients** - RDAS keeps serving the last good snapshot and
  flags freshness via `meta.stale`.

Full rationale, trade-offs, and the answers to the design/scaling/resilience questions are in
**[`docs/architecture.md`](docs/architecture.md)**.

## Stack
Java 17 - Spring Boot 3.3 - Spring Web + Spring Web Services (JAXB) - Spring Security -
Caffeine (L1) - Redis (optional L2 + distributed lock) - Resilience4j - springdoc OpenAPI -
Micrometer/Prometheus - JUnit 5 + MockMvc + WireMock - Docker - Kubernetes (kustomize).

## Quick start

### Option A - full stack offline (recommended for review)
Runs RDAS + Redis + a **WireMock SOAP stub**, so nothing depends on the public endpoint:
```bash
docker compose up --build
# RDAS    -> http://localhost:8080
# Swagger -> http://localhost:8080/swagger-ui.html
# WireMock-> http://localhost:8081  (stub inspection)
```
The docker profile refreshes every 5 min so you can watch the cycle.
The WireMock stub contains **7 sample countries** (KE, UG, TZ, US, GB, FR, DE) — enough to exercise
every filter, sort, and pagination feature. For the full ~250-country dataset use Option B.

### Option B - run locally against the live SOAP service
```bash
mvn spring-boot:run
# uses the live upstream by default; reads served from the warmed snapshot
```
> On first startup the app fetches ~250 countries from the live SOAP endpoint
> (`webservices.oorsprong.org`). If you see `503` responses, the upstream may be temporarily
> unavailable — use Option A for a guaranteed offline experience.

### Build & test
```bash
mvn verify          # compiles + runs unit, web-layer and WireMock integration tests
```
The WireMock integration test validates the JAXB bindings against a recorded SOAP contract.
Option B above runs against the live CountryInfo endpoint
(`http://webservices.oorsprong.org/websamples.countryinfo/CountryInfoService.wso`).

## Try it
```bash
# Public endpoints - no auth needed
curl "http://localhost:8080/api/v1/countries?continent=Africa&sort=name,asc&size=5"
curl "http://localhost:8080/api/v1/countries/KE"
curl "http://localhost:8080/api/v1/countries/FR/currency-peers"
curl "http://localhost:8080/api/v1/currencies"

# Admin endpoint - requires X-Admin-Api-Key header
curl -X POST http://localhost:8080/api/v1/admin/refresh \
     -H "X-Admin-Api-Key: changeme-local-dev"
```
Full API reference: **[`docs/api.md`](docs/api.md)** - live Swagger UI at `/swagger-ui.html`.

## Endpoints at a glance
| Method | Path | Purpose |
|--------|------|---------|
| GET | `/api/v1/countries` | search/filter/sort/paginate |
| GET | `/api/v1/countries/{iso}` | country detail |
| GET | `/api/v1/countries/{iso}/currency-peers` | countries sharing a currency |
| GET | `/api/v1/continents` `/currencies` `/languages` | reference lists |
| POST | `/api/v1/admin/refresh` | force an out-of-band refresh |
| GET | `/actuator/health/{liveness,readiness}` - `/actuator/prometheus` | ops |

## Configuration
| Property (env) | Default | Meaning |
|----------------|---------|---------|
| `RDAS_SOAP_BASE_URL` | live oorsprong endpoint | upstream SOAP URL |
| `RDAS_ADMIN_API_KEY` | `changeme-local-dev` | secret for `X-Admin-Api-Key` header - **change in production** |
| `RDAS_REDIS_ENABLED` | `false` | enable shared L2 + single-flight refresh lock |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis location |
| `RDAS_REFRESH_INTERVAL_MS` | `86400000` (24h) | full-dataset refresh cadence |
| `rdas.cache.stale-after` | `PT26H` | when a served snapshot is flagged `stale` |

Redis is **optional** - disabled by default, and the service degrades gracefully if it goes away.

The admin API key default (`changeme-local-dev`) is intentionally weak for local dev. In
Kubernetes it is injected from the `rdas-secrets` Secret (see [`k8s/secret.yaml`](k8s/secret.yaml)).

## Project layout
```
src/main/java/com/loop/dfs/rdas/
  api/            controllers, DTOs, mapper, RFC 7807 error handling
  application/    query + refresh use cases over the snapshot
  domain/model/   immutable Country/Currency/Continent/Language/Snapshot
  soap/           anti-corruption layer: SOAP client + JAXB DTOs
  infrastructure/ Redis snapshot store + distributed lock (+ no-op fallbacks)
  config/         SOAP/cache/OpenAPI/scheduling/health wiring
k8s/              kustomize base manifests (deployment, redis, hpa, ingress, netpol, ...)
k8s/overlays/     environment overlays - dev (1 replica, WireMock) / prod (3 replicas, TLS)
mock/wiremock/    offline SOAP stub (mappings + canned responses)
docs/             architecture, API, k8s deploy + troubleshooting guides
```

## Deliverables map
| Asked for | Here |
|-----------|------|
| Source code | this repo |
| Architecture diagram | [`docs/architecture-diagram.svg`](docs/architecture-diagram.svg) |
| Architecture & design write-up (Parts 1/3/4/6) | [`docs/architecture.md`](docs/architecture.md) |
| API documentation | [`docs/api.md`](docs/api.md) + Swagger UI |
| README | this file |
| K8s deployment scripts | [`k8s/`](k8s/) |
| K8s deployment guide | [`docs/deployment-kubernetes.md`](docs/deployment-kubernetes.md) |
| K8s troubleshooting guide | [`docs/troubleshooting-kubernetes.md`](docs/troubleshooting-kubernetes.md) |

