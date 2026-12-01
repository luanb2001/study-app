#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "$0")/.."

port=${T05_POSTGRES_PORT:-$((49152 + RANDOM % 16384))}

if [[ ! $port =~ ^[1-9][0-9]{3,4}$ ]] || (( port < 1024 || port > 65535 )); then
    printf 'T05_POSTGRES_PORT deve estar entre 1024 e 65535.\n' >&2
    exit 1
fi

cluster_dir=$(mktemp -d /tmp/study-summary-postgres.XXXXXXXX)

cleanup() {
    if pg_ctl -D "$cluster_dir/data" status >/dev/null 2>&1 &&
        ! pg_ctl -D "$cluster_dir/data" -m fast -w stop; then
        printf 'Falha ao parar o PostgreSQL temporário em %s.\n' "$cluster_dir" >&2
        exit 1
    fi

    rm -rf -- "$cluster_dir"
}

trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

password=$(openssl rand -hex 24)
printf '%s\n' "$password" > "$cluster_dir/password"
initdb -D "$cluster_dir/data" --username=studyapp_t05 --encoding=UTF8 --no-locale \
    --auth=scram-sha-256 --pwfile="$cluster_dir/password" >/dev/null
rm -- "$cluster_dir/password"

if ! pg_ctl -D "$cluster_dir/data" -l "$cluster_dir/postgres.log" -w -t 30 \
    -o "-h 127.0.0.1 -p $port -c unix_socket_directories=" start; then
    cat "$cluster_dir/postgres.log" >&2
    exit 1
fi

T05_DATABASE_URL="jdbc:postgresql://127.0.0.1:$port/postgres" \
    T05_DATABASE_PASSWORD="$password" mvn "-Dtest=${1:-StudySummaryPostgresIT}" test
