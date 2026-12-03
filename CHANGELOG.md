# Historial de cambios

Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/); desde la 1.0.0, versiones con
[versionado semántico](https://semver.org/lang/es/).

## [1.0.0] - 2026-12-03 · Entrega final (monitoreo 90 % y mantenimiento 100 %)

### Agregado
- Reporte de asistencia en **PDF** (OpenPDF) además del Excel, con los mismos totales (RF-07).
- Registro por **DNI con confirmación**: el auxiliar ve la foto y los datos del estudiante antes de
  confirmar, y el aviso si ya registró su ingreso (RF-10).
- **Monitoreo:** Spring Boot Actuator y Micrometer (`/actuator/health`, `/metrics`, `/prometheus`,
  `/loggers`), pantalla *Monitoreo* con 15 KPI y gráficos, logs en texto, JSON (ECS) y de errores,
  alertas por umbral en el log, prueba de carga (`scripts/PruebaCarga.java`).
- **Mantenimiento:** tarea nocturna (avisos antiguos, ANALYZE, espacio usado), scripts de respaldo,
  restauración, respaldo programado y verificación de salud; plan en `MANTENIMIENTO.md`.
- Integración continua con GitHub Actions, Dependabot y plantilla de incidencias.

## Avances 70 % y 80 % · Seguridad y despliegue

### Cambiado
- Contraseñas con BCrypt y migración automática de las cuentas con el hash anterior.
- Cabeceras `Content-Security-Policy`, `Referrer-Policy` y `Permissions-Policy`; máximo de 64 caracteres por contraseña.

### Agregado
- Pruebas de seguridad (`SeguridadAccesoTest`, `SeguridadWebTest`) y reporte `SEGURIDAD.md`.
- `Dockerfile`, Maven Wrapper, configuración por variables de entorno y guía `DESPLIEGUE.md` (Render).

## Avance 60 % · Sistema completo y pruebas de software

### Agregado
- Inasistencia automática al cierre del día, administración (usuarios, estudiantes, tutores,
  horario, calendario y año escolar), justificaciones, alertas y avisos por WhatsApp
  (manuales y automáticos con la Cloud API de Meta).
- Foto del estudiante al escanear, PWA instalable con registro sin conexión.
- Pruebas unitarias, parametrizadas, con dobles (Mockito) y de integración (MockMvc).

## Tercer avance (APF3) · Primer sistema funcional

### Agregado
- Inicio de sesión por rol y auditoría (RF-12), credenciales QR (RF-11), registro de ingreso por QR
  (RF-01) con clasificación automática (RF-02) y reporte en Excel (RF-07).
