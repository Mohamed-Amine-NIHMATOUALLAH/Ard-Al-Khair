#!/usr/bin/env bash
set -euo pipefail

project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
backend_dir="$project_root/Ard Al Khair Backend"
realm_url='http://127.0.0.1:9090/realms/ard-al-khair/.well-known/openid-configuration'

colima start --memory 5
for swapfile in /swapfile /swapfile2; do
  if ! colima ssh -- test -f "$swapfile"; then
    colima ssh -- sudo fallocate -l 2G "$swapfile"
    colima ssh -- sudo chmod 600 "$swapfile"
    colima ssh -- sudo mkswap "$swapfile" >/dev/null
  fi
  if ! colima ssh -- grep -q "^$swapfile " /proc/swaps; then
    colima ssh -- sudo swapon "$swapfile"
  fi
done
if ! curl --silent --fail --max-time 5 "$realm_url" >/dev/null; then
  printf 'Keycloak natif indisponible sur 127.0.0.1:9090. Démarrez /Volumes/DQ1/keycloak/keycloak-26.8.2/bin/kc.sh start-dev --http-port=9090 --http-host=127.0.0.1.\n' >&2
  exit 1
fi

export COLIMA_HOST_IP
COLIMA_HOST_IP="$(colima ssh -- getent hosts host.lima.internal | awk 'NR==1 {print $1}')"
if [[ -z "$COLIMA_HOST_IP" ]]; then
  printf 'Adresse de l’hôte Colima introuvable.\n' >&2
  exit 1
fi

compose() {
  (cd "$backend_dir" && docker --context colima compose \
    -f compose.yml -f compose.local-memory.yml -f compose.native-keycloak.yml \
    --profile access --profile cloud --profile irrigation --profile mail-test "$@")
}

wait_for() {
  local name="$1" url="$2"
  for attempt in $(seq 1 120); do
    if curl --silent --fail --max-time 3 "$url" >/dev/null; then
      printf '%s prêt.\n' "$name"
      return 0
    fi
    sleep 2
  done
  printf '%s indisponible : %s\n' "$name" "$url" >&2
  return 1
}

wait_container() {
  local service="$1" id state
  for attempt in $(seq 1 120); do
    id="$(compose ps -q "$service")"
    if [[ -n "$id" ]]; then
      state="$(docker --context colima inspect "$id" --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}')"
      if [[ "$state" == healthy || "$state" == running ]]; then
        printf '%s prêt.\n' "$service"
        return 0
      fi
    fi
    sleep 2
  done
  printf '%s ne devient pas sain.\n' "$service" >&2
  return 1
}

# Explicit dependencies keep the separate Docker Keycloak realm stopped.
compose up -d --no-build --no-deps postgres rabbitmq mailpit
wait_container postgres
wait_container rabbitmq
wait_container mailpit
compose up -d --no-build --no-deps config-server
wait_container config-server
compose up -d --no-build --no-deps discovery-server
wait_for Discovery http://127.0.0.1:8761/actuator/health/readiness
compose up -d --no-build --no-deps access-service parcel-service sensor-service
wait_for Access http://127.0.0.1:8081/actuator/health
wait_for Parcelles http://127.0.0.1:8082/actuator/health
wait_for Capteurs http://127.0.0.1:8083/actuator/health
compose up -d --no-build --no-deps crop-engine irrigation-engine irrigation-service disease-ai-service disease-service
wait_for Irrigation http://127.0.0.1:8084/actuator/health
wait_for Maladies http://127.0.0.1:8087/actuator/health
compose up -d --no-build --no-deps notification-service history-service dashboard-service
wait_for Notifications http://127.0.0.1:8086/actuator/health
wait_for Historique http://127.0.0.1:8088/actuator/health
wait_for Dashboard http://127.0.0.1:8085/actuator/health
compose up -d --no-build --no-deps api-gateway
wait_for Gateway http://127.0.0.1:8080/actuator/health
printf 'Backend prêt. Gateway : http://127.0.0.1:8080\n'
