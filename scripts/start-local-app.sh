#!/usr/bin/env bash
set -euo pipefail

project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
backend_dir="$project_root/Ard Al Khair Backend"
frontend_dir="$project_root/Ard Al Khair frontend"

colima start --memory 5

compose() {
  (
    cd "$backend_dir"
    docker --context colima compose -f compose.yml -f compose.local-memory.yml \
      --profile access --profile cloud --profile irrigation "$@"
  )
}

wait_for_health() {
  local name="$1" url="$2"
  for attempt in $(seq 1 180); do
    if curl --silent --fail --max-time 3 "$url" >/dev/null; then
      printf '%s prêt.\n' "$name"
      return 0
    fi
    sleep 2
  done
  printf '%s ne répond pas : %s\n' "$name" "$url" >&2
  return 1
}

compose up -d --no-build postgres rabbitmq keycloak config-server discovery-server access-service
wait_for_health Keycloak http://127.0.0.1:9090/realms/ard-al-khair/.well-known/openid-configuration
wait_for_health Access http://127.0.0.1:8081/actuator/health
compose up -d --no-build crop-engine parcel-service
wait_for_health Parcelles http://127.0.0.1:8082/actuator/health
compose up -d --no-build sensor-service
wait_for_health Capteurs http://127.0.0.1:8083/actuator/health
compose up -d --no-build irrigation-engine irrigation-service
wait_for_health Irrigation http://127.0.0.1:8084/actuator/health
compose up -d --no-build disease-ai-service disease-service
wait_for_health Maladies http://127.0.0.1:8087/actuator/health
compose up -d --no-build notification-service
wait_for_health Notifications http://127.0.0.1:8086/actuator/health
compose up -d --no-build history-service
wait_for_health Historique http://127.0.0.1:8088/actuator/health
compose up -d --no-build dashboard-service
wait_for_health Dashboard http://127.0.0.1:8085/actuator/health
compose up -d --no-build api-gateway
wait_for_health Gateway http://127.0.0.1:8080/actuator/health

frontend_pid=""
if ! curl --silent --fail --max-time 3 http://127.0.0.1:4200/ >/dev/null; then
  cd "$frontend_dir"
  npm start -- --host 127.0.0.1 &
  frontend_pid=$!
fi

for attempt in $(seq 1 90); do
  if curl --silent --fail --max-time 3 \
      http://127.0.0.1:4200/ >/dev/null \
    && curl --silent --fail --max-time 3 \
      http://127.0.0.1:8080/actuator/health >/dev/null \
    && curl --silent --fail --max-time 3 \
      http://127.0.0.1:8085/actuator/health >/dev/null \
    && curl --silent --fail --max-time 3 \
      http://127.0.0.1:8088/actuator/health >/dev/null \
    && curl --silent --fail --max-time 3 \
      http://127.0.0.1:9090/realms/ard-al-khair/.well-known/openid-configuration >/dev/null; then
    open http://localhost:4200/previsions-irrigation
    printf 'Application ouverte : http://localhost:4200/previsions-irrigation\n'
    if [[ -n "$frontend_pid" ]]; then
      printf 'Laissez ce Terminal ouvert pour maintenir Angular en fonctionnement.\n'
      wait "$frontend_pid"
    fi
    exit 0
  fi
  sleep 2
done

printf 'Démarrage incomplet. Vérifiez les sorties Angular ci-dessus et les services Compose.\n' >&2
exit 1
