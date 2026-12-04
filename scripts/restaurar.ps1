<#
.SYNOPSIS
  SICA-QR - Restaura un respaldo hecho con respaldo.ps1.

.DESCRIPTION
  Reemplaza el contenido de la base de datos por el del respaldo (pg_restore --clean).
  Antes de restaurar: detener SICA-QR (Stop en VS Code) para que nadie registre datos mientras tanto.
  Para restaurar las fotos y documentos, descomprimir archivos_AAAAMMDD_HHMM.zip en la carpeta del proyecto.

.EXAMPLE
  .\scripts\restaurar.ps1 -Archivo respaldos\sica_qr_20261203_2300.backup
.EXAMPLE
  # Prueba de restauracion en una base aparte (no toca la base real)
  .\scripts\restaurar.ps1 -Archivo respaldos\sica_qr_20261203_2300.backup -Base sica_qr_prueba -Crear
#>
param(
    [Parameter(Mandatory = $true)][string]$Archivo,
    [string]$Servidor = "localhost",
    [int]$Puerto = 5432,
    [string]$Base = "sica_qr",
    [string]$Usuario = "postgres",
    [string]$Conexion = "",
    [switch]$Crear,
    [switch]$SinConfirmar
)

$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)

function Buscar-Herramienta([string]$nombre) {
    $comando = Get-Command $nombre -ErrorAction SilentlyContinue
    if ($comando) { return $comando.Source }
    $instaladas = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\$nombre.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int]($_.Directory.Parent.Name -replace '\D', '') } -Descending
    if ($instaladas) { return $instaladas[0].FullName }
    throw "No se encontro $nombre. Instale PostgreSQL o agregue su carpeta bin al PATH."
}

if (-not (Test-Path $Archivo)) { throw "No existe el archivo $Archivo" }
if ($Archivo -like "*.zip") {
    Write-Host "Ese .zip tiene las fotos y los documentos, no la base de datos." -ForegroundColor Yellow
    Write-Host "Para la base use el archivo sica_qr_AAAAMMDD_HHMM.backup. El .zip se descomprime en la carpeta del proyecto." -ForegroundColor Yellow
    exit 1
}
$pgRestore = Buscar-Herramienta "pg_restore"
$destino = if ($Conexion) { "la base de la conexion indicada" } else { "la base '$Base' en ${Servidor}:$Puerto" }

if (-not $SinConfirmar) {
    Write-Host "Se reemplazaran TODOS los datos de $destino por los del respaldo $Archivo." -ForegroundColor Yellow
    $respuesta = Read-Host "Escriba SI para continuar"
    if ($respuesta -ne "SI") { Write-Host "Cancelado."; exit 0 }
}

if ($Crear -and -not $Conexion) {
    $createdb = Buscar-Herramienta "createdb"
    & $createdb -h $Servidor -p "$Puerto" -U $Usuario $Base
}

$argumentos = @("--clean", "--if-exists", "--no-owner", "--no-privileges", "--exit-on-error")
if ($Crear) { $argumentos = @("--no-owner", "--no-privileges", "--exit-on-error") }
if ($Conexion) {
    $argumentos += @("-d", $Conexion)
} else {
    $argumentos += @("-h", $Servidor, "-p", "$Puerto", "-U", $Usuario, "-d", $Base)
}
& $pgRestore @argumentos $Archivo
if ($LASTEXITCODE -ne 0) {
    Write-Host "pg_restore termino con el codigo $LASTEXITCODE. Revise los mensajes de arriba." -ForegroundColor Red
    exit 1
}
Write-Host "Restauracion completa en $destino. Ya puede iniciar SICA-QR." -ForegroundColor Green
