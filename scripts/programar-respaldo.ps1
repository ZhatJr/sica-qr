<#
.SYNOPSIS
  SICA-QR - Programa el respaldo diario en el Programador de tareas de Windows.

.DESCRIPTION
  Crea la tarea "SICA-QR respaldo diario", que ejecuta respaldo.ps1 todos los dias a la hora indicada.
  Como la tarea corre sola, la contrasena de PostgreSQL debe estar en pgpass.conf: con -GuardarClave
  este script la pide y la guarda en %APPDATA%\postgresql\pgpass.conf (archivo propio del usuario de
  Windows, es el metodo estandar de PostgreSQL).

.EXAMPLE
  .\scripts\programar-respaldo.ps1 -GuardarClave
.EXAMPLE
  .\scripts\programar-respaldo.ps1 -Hora 22:30 -Dias 30
.EXAMPLE
  # Quitar la tarea
  Unregister-ScheduledTask -TaskName "SICA-QR respaldo diario"
#>
param(
    [string]$Hora = "23:00",
    [int]$Dias = 14,
    [string]$Servidor = "localhost",
    [int]$Puerto = 5432,
    [string]$Base = "sica_qr",
    [string]$Usuario = "postgres",
    [switch]$GuardarClave
)

$ErrorActionPreference = "Stop"
$proyecto = Split-Path -Parent $PSScriptRoot
$script = Join-Path $PSScriptRoot "respaldo.ps1"

if ($GuardarClave) {
    $segura = Read-Host "Contrasena de PostgreSQL para $Usuario" -AsSecureString
    $clave = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
        [Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
    $carpetaPg = Join-Path $env:APPDATA "postgresql"
    New-Item -ItemType Directory -Force -Path $carpetaPg | Out-Null
    $pgpass = Join-Path $carpetaPg "pgpass.conf"
    $prefijo = "${Servidor}:${Puerto}:${Base}:${Usuario}:"
    $lineas = @()
    if (Test-Path $pgpass) { $lineas = @(Get-Content $pgpass | Where-Object { -not $_.StartsWith($prefijo) }) }
    $lineas += $prefijo + ($clave -replace '\\', '\\' -replace ':', '\:')
    Set-Content -Path $pgpass -Value $lineas -Encoding ASCII
    Write-Host "Contrasena guardada en $pgpass"
}

$argumentos = "-NoProfile -ExecutionPolicy Bypass -File `"$script`" -Servidor $Servidor -Puerto $Puerto -Base $Base -Usuario $Usuario -Dias $Dias"
$accion = New-ScheduledTaskAction -Execute "powershell.exe" -Argument $argumentos -WorkingDirectory $proyecto
$disparador = New-ScheduledTaskTrigger -Daily -At $Hora
Register-ScheduledTask -TaskName "SICA-QR respaldo diario" -Action $accion -Trigger $disparador `
    -Description "Respaldo diario de la base de datos de SICA-QR (scripts\respaldo.ps1)" -Force | Out-Null

Write-Host "Tarea 'SICA-QR respaldo diario' programada todos los dias a las $Hora (conserva $Dias dias)." -ForegroundColor Green
Write-Host "Probarla ahora: Start-ScheduledTask -TaskName 'SICA-QR respaldo diario'  y revisar respaldos\respaldos.log"
