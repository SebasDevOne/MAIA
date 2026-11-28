#!/usr/bin/env bash
# Que hace: demuestra que no se pierden datos (1) al recrear el contenedor y (2) al respaldar y restaurar.
# Compara la "huella" de cada tabla (cantidad de filas y hash de su contenido) antes y despues.
# Uso (Git Bash, desde cualquier carpeta):  bash docs/db/03-verificar-persistencia.sh
# Recrea el contenedor de Postgres (el volumen se conserva). No crear datos mientras se ejecuta.
set -euo pipefail
cd "$(dirname "$0")/../.."

COPIA=maia_verificacion
TMP=$(mktemp -d)

sql() { docker compose exec -T postgres psql -U maia -d "$1" -v ON_ERROR_STOP=1 -qAt; }

huella() {
    sql "$1" <<'SQL'
SELECT format('SELECT %L, count(*), md5(coalesce(string_agg(t::text, E''\n'' ORDER BY t::text), '''')) FROM %I t;',
              tablename, tablename)
FROM pg_tables WHERE schemaname = 'public' ORDER BY tablename
\gexec
SQL
}

esperar() {
    for _ in $(seq 1 60); do
        docker compose exec -T postgres pg_isready -h 127.0.0.1 -U maia -d maia >/dev/null 2>&1 && return 0
        read -r -t 1 <> <(:) || true
    done
    echo "FALLA: Postgres no respondio" >&2
    exit 1
}

comparar() {
    if diff "$TMP/antes.txt" "$1" >/dev/null; then
        echo "OK: $2"
    else
        echo "FALLA: $2. Diferencias (tabla|filas|hash):"
        diff "$TMP/antes.txt" "$1" || true
        exit 1
    fi
}

esperar
# El nombre de la base temporal no debe existir: asi el script nunca borra algo ajeno
if [ -n "$(echo "SELECT 1 FROM pg_database WHERE datname = '$COPIA'" | sql maia)" ]; then
    echo "Ya existe la base '$COPIA'; revisala y borrala antes de continuar." >&2
    exit 1
fi
CREADA=0
limpiar() {
    [ "$CREADA" = 1 ] && docker compose exec -T postgres dropdb -U maia --if-exists "$COPIA"
    rm -rf "$TMP"
}
trap limpiar EXIT

echo "== 1. Huella inicial (tabla|filas|hash)"
huella maia | tee "$TMP/antes.txt"

echo "== 2. Recreando el contenedor de Postgres"
docker compose up -d --force-recreate postgres
esperar
huella maia > "$TMP/reinicio.txt"
comparar "$TMP/reinicio.txt" "los datos sobreviven a recrear el contenedor"

echo "== 3. Respaldo y restauracion en una base temporal"
docker compose exec -T postgres pg_dump -U maia -d maia -Fc > "$TMP/maia.dump"
echo "Respaldo generado: $(wc -c < "$TMP/maia.dump") bytes"
docker compose exec -T postgres createdb -U maia "$COPIA"
CREADA=1
docker compose exec -T postgres pg_restore -U maia -d "$COPIA" --exit-on-error < "$TMP/maia.dump"
huella "$COPIA" > "$TMP/copia.txt"
comparar "$TMP/copia.txt" "la copia restaurada es identica a la original"

echo "== Verificacion de persistencia terminada sin diferencias"
