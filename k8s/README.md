# Kubernetes (INF-06)

Local deployment of the 12 microservices on a kind cluster. Persistent
backing services (MySQL, Kafka, MongoDB, Neo4j) stay **outside** the
cluster initially and are reached via `host.docker.internal` (see
`config.yaml`); disposable volumes / in-cluster stateful sets are a
later wave.

## Run

```bash
docker compose up -d   # MySQL, Kafka, MongoDB, Neo4j on the host
./k8s/deploy.sh        # kind cluster + images + manifests
```

## Discovery choice

Service discovery stays **Eureka** (`EUREKA_SERVICE_URL` in the
ConfigMap points at the in-cluster `eureka-server` Service). Kubernetes
DNS is used only for in-cluster addressing of the backing services via
`host.docker.internal`. Whether Eureka should be replaced by Kubernetes
DNS / a discovery abstraction is evaluated separately in LAB-04.

## Notes

- Probes are TCP socket probes: no service exposes Spring Actuator yet
  (OBS-01). HTTP `/actuator/health` probes replace these when it lands.
- `web-platform-secrets` holds local-only placeholder values; replace
  them before any non-local use.
- The Ingress targets `api-gateway` only and needs an ingress-nginx
  controller in the cluster; `deploy.sh` tolerates its absence.
