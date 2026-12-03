#!/usr/bin/env bash
# SICA-QR - Respaldo de la base de datos (Linux / macOS / servidor).
# Uso:
#   ./scripts/respaldo.sh                                   (base local sica_qr, usuario postgres)
#   ./scripts/respaldo.sh "postgresql://USUARIO:CLAVE@HOST/BASE?sslmode=require" 30
# Arg. 1: conexion (por defecto la base local)  Arg. 2: dias que se conservan (por defecto 14)
# La contrasena se toma de PGPASSWORD o de ~/.pgpass.
set -euo pipefail
cd "$(dirname "$0")/.."

CONEXION="${1:-postgresql://postgres@localhost:5432/sica_qr}"
DIAS="${2:-14}"
CARPETA="respaldos"
MARCA="$(date +%Y%m%d_%H%M)"
ARCHIVO="$CARPETA/sica_qr_$MARCA.backup"
mkdir -p "$CARPETA"

anotar() { echo "$(date '+%Y-%m-%d %H:%M:%S') $*" | tee -a "$CARPETA/respaldos.log"; }

pg_dump -Fc -f "$ARCHIVO" -d "$CONEXION" || { anotar "ERROR pg_dump fallo"; exit 1; }
OBJETOS="$(pg_restore --list "$ARCHIVO" | grep -vc '^;' || true)"
[ "$OBJETOS" -gt 0 ] || { anotar "ERROR el respaldo $ARCHIVO no se pudo verificar"; exit 1; }

ARCHIVOS="sin fotos ni documentos"
CARPETAS=""
for c in fotos justificaciones; do [ -d "$c" ] && [ -n "$(ls -A "$c" 2>/dev/null)" ] && CARPETAS="$CARPETAS $c"; done
if [ -n "$CARPETAS" ]; then
  tar -czf "$CARPETA/archivos_$MARCA.tar.gz" $CARPETAS
  ARCHIVOS="archivos_$MARCA.tar.gz"
fi

BORRADOS="$(find "$CARPETA" -maxdepth 1 -type f \( -name 'sica_qr_*.backup' -o -name 'archivos_*.tar.gz' \) -mtime +"$DIAS" -print -delete | wc -l)"
anotar "OK sica_qr_$MARCA.backup ($(du -h "$ARCHIVO" | cut -f1), $OBJETOS objetos verificados) - $ARCHIVOS - $BORRADOS respaldos antiguos borrados"
