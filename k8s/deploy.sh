#!/usr/bin/env bash
# INF-06: recreate the local kind cluster, build every service image,
# load it into kind, and apply the manifests. Persistent backing services
# (MySQL, Kafka, MongoDB, Neo4j) stay outside the cluster initially —
# start them first with `docker compose up -d` from the repo root.
set -euo pipefail
cd "$(dirname "$0")/.."

SERVICES="eureka-server api-gateway user-service hangman-service tictactoe-service chat-service security-service tictactoe-multiplayer-service hangman-multiplayer-service data-aggregation-service dots-and-boxes-service dots-and-boxes-multiplayer-service"

if ! kind get clusters 2>/dev/null | grep -qx web-platform; then
  kind create cluster --config k8s/kind-config.yaml --name web-platform
fi

for svc in $SERVICES; do
  echo "Building $svc"
  docker build -f "$svc/Dockerfile" -t "web-platform/$svc:local" .
  kind load docker-image "web-platform/$svc:local" --name web-platform
done

kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/config.yaml
kubectl apply -f k8s/services/
kubectl apply -f k8s/ingress.yaml || echo "Ingress apply skipped (no ingress-nginx in this cluster)"

echo "Waiting for deployments..."
kubectl rollout status deployment -n web-platform --timeout=300s || true
kubectl get pods,svc -n web-platform
