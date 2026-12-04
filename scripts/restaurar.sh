#!/usr/bin/env bash
# SICA-QR - Restaura un respaldo hecho con respaldo.sh o respaldo.ps1.
# Uso: ./scripts/restaurar.sh respaldos/sica_qr_20261203_2300.backup ["postgresql://USUARIO:CLAVE@HOST/BASE"]
# Detener SICA-QR antes de restaurar.
set -euo pipefail
ARCHIVO="${1:?Indique el archivo .backup}"
CONEXION="${2:-postgresql://postgres@localhost:5432/sica_qr}"
[ -f "$ARCHIVO" ] || { echo "No existe $ARCHIVO"; exit 1; }
read -r -p "Se reemplazaran TODOS los datos de la base por los de $ARCHIVO. Escriba SI para continuar: " R
[ "$R" = "SI" ] || { echo "Cancelado."; exit 0; }
pg_restore --clean --if-exists --no-owner --no-privileges --exit-on-error -d "$CONEXION" "$ARCHIVO"
echo "Restauracion completa. Ya puede iniciar SICA-QR."
