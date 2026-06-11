# RDAS - Kubernetes Deployment Guide

All manifests live in [`../k8s`](../k8s) and are wired together by `kustomization.yaml`.

## What's included
| File | Purpose |
|------|---------|
| `namespace.yaml` | dedicated `rdas` namespace |
| `configmap.yaml` | non-secret config (Redis host, SOAP URL, refresh interval, profile) |
| `secret.yaml` | `REDIS_PASSWORD` (replace the sample value) |
| `redis.yaml` | in-cluster Redis (L2 cache + distributed lock) + its Service |
| `deployment.yaml` | RDAS Deployment: 3 replicas, probes, resource limits, hardened securityContext |
| `service.yaml` | ClusterIP Service (`:80` -> pod `:8080`) |
| `ingress.yaml` | external routing (set your host + TLS) |
| `hpa.yaml` | HorizontalPodAutoscaler (CPU-based) |
| `poddisruptionbudget.yaml` | keeps a minimum available during voluntary disruptions |
| `networkpolicy.yaml` | restricts traffic to/from the pods |

## Prerequisites
- A cluster + `kubectl` context, and `kustomize` (or `kubectl` >=1.14 with `-k`).
- An image pushed to a registry your cluster can pull. Build & push:
  ```bash
  docker build -t ghcr.io/loop-dfs/rdas:1.0.0 .
  docker push ghcr.io/loop-dfs/rdas:1.0.0
  ```
  Then set that reference in `deployment.yaml` (`image:`), or via a kustomize `images:` override.

## Deploy
```bash
# 1. Set a real Redis password (do NOT ship the sample secret).
kubectl create secret generic rdas-secrets \
  --namespace rdas --from-literal=REDIS_PASSWORD="$(openssl rand -base64 24)" \
  --dry-run=client -o yaml > k8s/secret.yaml   # or manage via your secrets tooling

# 2. Apply everything.
kubectl apply -k k8s/

# 3. Watch rollout.
kubectl -n rdas rollout status deployment/rdas
kubectl -n rdas get pods -w
```

## Verify
```bash
kubectl -n rdas port-forward svc/rdas 8080:80
curl localhost:8080/actuator/health/readiness        # -> UP once the snapshot is warm
curl "localhost:8080/api/v1/countries?size=3"
```

## Configuration knobs (ConfigMap)
| Key | Meaning |
|-----|---------|
| `RDAS_SOAP_BASE_URL` | upstream CountryInfo endpoint (per-cluster) |
| `RDAS_REDIS_ENABLED` | `true` enables shared L2 + single-flight refresh lock |
| `REDIS_HOST` / `REDIS_PORT` | Redis location (`rdas-redis` in-cluster) |
| `RDAS_REFRESH_INTERVAL_MS` | how often to re-pull the full dataset (default 24h) |
| `SPRING_PROFILES_ACTIVE` | `k8s` |

Edit the ConfigMap and `kubectl rollout restart deployment/rdas` to pick up changes.

## Probes (why they're split)
- **liveness** -> `/actuator/health/liveness`: only fails if the process is wedged. Crucially it
  does **not** depend on the upstream SOAP service, so a provider outage never triggers restarts.
- **readiness** -> `/actuator/health/readiness`: includes the `referenceData` contributor, so a pod
  with no usable snapshot is pulled from the Service until it's warm.
- **startup** -> `/actuator/health/readiness` with a generous failure budget: gives the app time to
  warm the snapshot before liveness begins.

## Scaling
- HPA scales on CPU by default; add a custom/request-rate metric for finer control.
- Scaling out does **not** increase SOAP traffic: the distributed lock means one instance refreshes
  per cycle and the rest adopt the shared Redis snapshot.
- For very high read volume, front the Service with a CDN (responses are stable between refreshes).

## Production hardening checklist
- [ ] Replace the sample `secret.yaml` with managed secrets (Sealed Secrets / External Secrets / Vault).
- [ ] Set real ingress host + TLS (cert-manager).
- [ ] Lock down `/api/v1/admin/**` (auth and/or NetworkPolicy/ingress to internal only).
- [ ] Run Redis with persistence/HA (or a managed Redis) if you rely on warm-restart adoption.
- [ ] Wire `/actuator/prometheus` into your Prometheus + add the alert rules from the troubleshooting guide.

