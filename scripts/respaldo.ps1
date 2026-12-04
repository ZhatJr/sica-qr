<#
.SYNOPSIS
  SICA-QR - Respaldo de la base de datos, las fotos y los documentos de justificacion.

.DESCRIPTION
  1. Respalda PostgreSQL con pg_dump en formato comprimido (-Fc) en la carpeta respaldos\.
  2. Verifica que el respaldo se pueda leer (pg_restore --list).
  3. Comprime las carpetas fotos\ y justificaciones\ (si tienen archivos).
  4. Borra los respaldos con mas dias que -Dias (por defecto 14).
  5. Anota el resultado en respaldos\respaldos.log.

  La contrasena se toma de la variable PGPASSWORD o del archivo pgpass.conf de PostgreSQL
  (ver programar-respaldo.ps1 -GuardarClave). Si no hay ninguna, pg_dump la pide.

.EXAMPLE
  .\scripts\respaldo.ps1
.EXAMPLE
  .\scripts\respaldo.ps1 -Dias 30
.EXAMPLE
  # Base de datos en la nube (URL externa de Render)
  .\scripts\respaldo.ps1 -Conexion "postgresql://USUARIO:CLAVE@HOST/BASE?sslmode=require"
#>
param(
    [string]$Servidor = "localhost",
    [int]$Puerto = 5432,
    [string]$Base = "sica_qr",
    [string]$Usuario = "postgres",
    [string]$Conexion = "",
    [string]$Carpeta = "respaldos",
    [int]$Dias = 14
)

$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)   # carpeta del proyecto

function Buscar-Herramienta([string]$nombre) {
    $comando = Get-Command $nombre -ErrorAction SilentlyContinue
    if ($comando) { return $comando.Source }
    $instaladas = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\$nombre.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int]($_.Directory.Parent.Name -replace '\D', '') } -Descending
    if ($instaladas) { return $instaladas[0].FullName }
    throw "No se encontro $nombre. Instale PostgreSQL o agregue su carpeta bin al PATH."
}

function Anotar([string]$texto) {
    $linea = "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') $texto"
    Add-Content -Path (Join-Path $Carpeta "respaldos.log") -Value $linea -Encoding UTF8
    Write-Host $linea
}

$pgDump = Buscar-Herramienta "pg_dump"
$pgRestore = Buscar-Herramienta "pg_restore"
New-Item -ItemType Directory -Force -Path $Carpeta | Out-Null

$marca = Get-Date -Format "yyyyMMdd_HHmm"
$archivo = Join-Path $Carpeta "sica_qr_$marca.backup"

# 1. Base de datos
$argumentos = @("-Fc", "-f", $archivo)
if ($Conexion) {
    $argumentos += @("-d", $Conexion)
} else {
    $argumentos += @("-h", $Servidor, "-p", "$Puerto", "-U", $Usuario, "-d", $Base)
}
Write-Host "Respaldando la base de datos con $pgDump ..."
& $pgDump @argumentos
if ($LASTEXITCODE -ne 0) {
    Anotar "ERROR pg_dump termino con el codigo $LASTEXITCODE"
    exit 1
}

# 2. Verificacion: el respaldo se puede leer
$objetos = (& $pgRestore --list $archivo | Where-Object { $_ -notmatch '^;' -and $_.Trim() -ne '' }).Count
if ($LASTEXITCODE -ne 0 -or $objetos -eq 0) {
    Anotar "ERROR el respaldo $archivo no se pudo verificar"
    exit 1
}
$tamano = [math]::Round((Get-Item $archivo).Length / 1MB, 2)

# 3. Fotos y documentos
$carpetasArchivos = @("fotos", "justificaciones") | Where-Object {
    (Test-Path $_) -and (Get-ChildItem $_ -Recurse -File -ErrorAction SilentlyContinue | Select-Object -First 1)
}
$textoArchivos = "sin fotos ni documentos"
if ($carpetasArchivos) {
    $zip = Join-Path $Carpeta "archivos_$marca.zip"
    Compress-Archive -Path $carpetasArchivos -DestinationPath $zip -Force
    $textoArchivos = "archivos_$marca.zip ($([math]::Round((Get-Item $zip).Length / 1MB, 2)) MB)"
}

# 4. Retencion: borrar respaldos antiguos
$limite = (Get-Date).AddDays(-$Dias)
$borrados = @(Get-ChildItem $Carpeta -File |
    Where-Object { $_.Name -match '^(sica_qr|archivos)_\d{8}_\d{4}\.(backup|zip)$' -and $_.LastWriteTime -lt $limite })
if ($borrados.Count -gt 0) { $borrados | Remove-Item -Force }

Anotar "OK sica_qr_$marca.backup ($tamano MB, $objetos objetos verificados) - $textoArchivos - $($borrados.Count) respaldos antiguos borrados (mas de $Dias dias)"
