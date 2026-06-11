# RDAS - Kubernetes Troubleshooting Guide

A symptom-first runbook. Most issues fall into: pod won't become ready, data looks stale/empty,
Redis problems, or upstream SOAP problems.

## First moves (always)
```bash
kubectl -n rdas get pods                      # phase, restarts, readiness
kubectl -n rdas describe pod <pod>            # events: image pull, probe failures, OOM
kubectl -n rdas logs <pod> --tail=200         # app logs (carry X-Correlation-Id)
kubectl -n rdas logs <pod> --previous         # logs from a crashed/restarted container
curl <pod>:8080/actuator/health               # full health incl. referenceData + circuit breaker
```
Every log line and response carries a correlation id - grep it across pods to trace one request.

---

## Pod not Ready / stuck `0/1`
**Readiness probe failing** because the snapshot isn't loaded yet.
- Expected briefly at startup while warming. If it persists, the pod can't build a snapshot.
- Check readiness detail:
  ```bash
  curl <pod>:8080/actuator/health/readiness
  ```
  If `referenceData` is `DOWN`, the instance has no snapshot ->
  1. Is the upstream reachable from the pod? (see SOAP section)
  2. If Redis is enabled, can the pod adopt a shared snapshot? (see Redis section)
- **Liveness should still be UP** during an upstream outage by design - if liveness is flapping and
  restarting pods during a SOAP outage, that's a misconfiguration; liveness must not depend on SOAP.

## CrashLoopBackOff
```bash
kubectl -n rdas logs <pod> --previous
kubectl -n rdas describe pod <pod>    # look for OOMKilled / non-zero exit
```
- **OOMKilled** -> raise memory limits in `deployment.yaml` (heap is small here, but JVM + metadata
  needs headroom; current request/limit is 512Mi/768Mi).
- **Config/bind errors** in logs -> a bad ConfigMap value (e.g. malformed `RDAS_REFRESH_INTERVAL_MS`).

## ImagePullBackOff / ErrImagePull
- Image ref in `deployment.yaml` is wrong, or the registry needs credentials.
  ```bash
  kubectl -n rdas describe pod <pod> | grep -A3 Events
  kubectl -n rdas create secret docker-registry regcred --docker-server=... --docker-username=... --docker-password=...
  ```
  Reference the pull secret via `imagePullSecrets` if your registry is private.

---

## Data is empty (503) or stale (`meta.stale=true`)
- `503 reference-data-unavailable`: no snapshot yet - cold start while upstream is unreachable and
  no Redis snapshot to adopt. Resolve the upstream/Redis path; the `Retry-After` header tells
  clients when to retry.
- `meta.stale=true` on otherwise-good responses: refreshes have been failing for longer than
  `stale-after` (26h). Data is still served (by design). Diagnose **why refresh fails**:
  ```bash
  curl <pod>:8080/actuator/metrics/rdas.snapshot.age.seconds
  curl <pod>:8080/actuator/health    # check countryInfoSoap circuit breaker state
  kubectl -n rdas logs <pod> | grep -i refresh
  ```
- Force a refresh once the cause is fixed:
  ```bash
  curl -X POST <pod>:8080/api/v1/admin/refresh
  ```

## Upstream SOAP problems
Symptoms: refresh failures in logs, circuit breaker `OPEN`, growing `rdas.snapshot.age.seconds`.
```bash
# Is the upstream reachable from inside the pod?
kubectl -n rdas exec <pod> -- sh -c 'wget -qO- --post-data="" "$RDAS_SOAP_BASE_URL" | head'
```
- Breaker `OPEN` is the system protecting itself - it will probe again
  (`wait-duration-in-open-state`, 30s) and self-heal when upstream recovers.
- If the upstream URL/firewall changed, fix `RDAS_SOAP_BASE_URL` in the ConfigMap and restart.
- Remember: reads keep working off the existing snapshot throughout. This is usually **not** a
  page-someone-at-3am event unless `snapshot age` is approaching your SLO.

## Redis problems
With `RDAS_REDIS_ENABLED=true`:
```bash
kubectl -n rdas get pods -l app=rdas-redis
kubectl -n rdas exec deploy/rdas-redis -- redis-cli ping        # PONG
kubectl -n rdas exec deploy/rdas-redis -- redis-cli --no-auth-warning -a "$REDIS_PASSWORD" ping
```
- RDAS **degrades gracefully** if Redis is down: the snapshot store and lock fail closed, each pod
  just refreshes independently from SOAP. So Redis being down should not take the API down.
- If pods can't reach Redis but Redis is healthy, check the **NetworkPolicy** (it restricts
  traffic) and the `REDIS_HOST` value (`rdas-redis`).

## NetworkPolicy blocking traffic
If connectivity worked before applying policies and broke after:
```bash
kubectl -n rdas get networkpolicy
kubectl -n rdas describe networkpolicy <name>
```
- Ensure ingress allows the ingress-controller namespace to reach pods on 8080, and egress allows
  DNS, Redis, and the upstream SOAP endpoint. Temporarily delete the policy to confirm it's the
  cause, then tighten.

## HPA not scaling
```bash
kubectl -n rdas get hpa
kubectl -n rdas describe hpa rdas
kubectl top pods -n rdas         # requires metrics-server
```
- `<unknown>` targets usually mean **metrics-server isn't installed** or resource *requests* aren't
  set (they are, in `deployment.yaml`). Install metrics-server.

---

## Health & metrics cheat-sheet
| Check | Command |
|-------|---------|
| Readiness (snapshot warm?) | `curl <pod>:8080/actuator/health/readiness` |
| Liveness | `curl <pod>:8080/actuator/health/liveness` |
| Snapshot age (key SLI) | `curl <pod>:8080/actuator/metrics/rdas.snapshot.age.seconds` |
| Country count | `curl <pod>:8080/actuator/metrics/rdas.snapshot.countries` |
| Refresh timer | `curl <pod>:8080/actuator/metrics/rdas.soap.refresh` |
| Force refresh | `curl -X POST <pod>:8080/api/v1/admin/refresh` |

## Suggested alerts (Prometheus)
- **`rdas.snapshot.age.seconds` > SLO** (e.g. 30h) - the single most important alert; it's the
  user-facing freshness SLI and catches sustained refresh failure regardless of root cause.
- Circuit breaker `countryInfoSoap` `OPEN` for > N minutes.
- Readiness `DOWN` across a high fraction of replicas.
- Do **not** alert on individual SOAP refresh errors - transient failures are expected and absorbed.

