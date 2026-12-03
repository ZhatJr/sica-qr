<#
.SYNOPSIS
  SICA-QR - Verifica que el sistema responda y registra la disponibilidad.

.DESCRIPTION
  Consulta /actuator/health, anota fecha, estado y tiempo de respuesta en logs\disponibilidad.csv y
  muestra la disponibilidad acumulada (verificaciones UP / total). Devuelve el codigo 1 si el sistema
  no responde, para usarlo en tareas programadas. Con -Programar crea una tarea de Windows que lo
  ejecuta cada 5 minutos (monitoreo externo de la disponibilidad).

.EXAMPLE
  .\scripts\verificar-salud.ps1
.EXAMPLE
  .\scripts\verificar-salud.ps1 -Url https://sica-qr.onrender.com
.EXAMPLE
  .\scripts\verificar-salud.ps1 -Url https://sica-qr.onrender.com -Programar
#>
param(
    [string]$Url = "http://localhost:8080",
    [string]$Archivo = "logs\disponibilidad.csv",
    [switch]$Programar
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Set-Location (Split-Path -Parent $PSScriptRoot)
$Url = $Url.TrimEnd('/')

if ($Programar) {
    $argumentos = "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`" -Url $Url"
    $accion = New-ScheduledTaskAction -Execute "powershell.exe" -Argument $argumentos -WorkingDirectory (Get-Location)
    $disparador = New-ScheduledTaskTrigger -Once -At (Get-Date) -RepetitionInterval (New-TimeSpan -Minutes 5) `
        -RepetitionDuration (New-TimeSpan -Days 365)
    Register-ScheduledTask -TaskName "SICA-QR verificar salud" -Action $accion -Trigger $disparador `
        -Description "Comprueba cada 5 minutos que SICA-QR responda ($Url)" -Force | Out-Null
    Write-Host "Tarea 'SICA-QR verificar salud' programada cada 5 minutos contra $Url" -ForegroundColor Green
    exit 0
}

$inicio = Get-Date
try {
    $respuesta = Invoke-RestMethod -Uri "$Url/actuator/health" -TimeoutSec 90
    $estado = $respuesta.status
} catch {
    $estado = "DOWN"
}
$milisegundos = [int]((Get-Date) - $inicio).TotalMilliseconds

New-Item -ItemType Directory -Force -Path (Split-Path $Archivo) | Out-Null
if (-not (Test-Path $Archivo)) { Set-Content -Path $Archivo -Value "fecha,url,estado,ms" -Encoding UTF8 }
Add-Content -Path $Archivo -Value "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss'),$Url,$estado,$milisegundos" -Encoding UTF8

$registros = Import-Csv $Archivo | Where-Object { $_.url -eq $Url }
$arriba = @($registros | Where-Object { $_.estado -eq "UP" }).Count
$total = @($registros).Count
$disponibilidad = if ($total) { [math]::Round($arriba * 100 / $total, 2) } else { 0 }

$color = if ($estado -eq "UP") { "Green" } else { "Red" }
Write-Host "$Url -> $estado en $milisegundos ms" -ForegroundColor $color
Write-Host "Disponibilidad registrada: $disponibilidad % ($arriba de $total verificaciones)"
if ($estado -ne "UP") { exit 1 }
