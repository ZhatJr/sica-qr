# SICA-QR · Plan de mantenimiento (entrega final, 100 %)

## 1. Información general

| Campo | Valor |
|---|---|
| Proyecto | SICA-QR: Sistema web progresivo de control de asistencia escolar mediante código QR |
| Versión del sistema | 1.0.0 |
| Fecha | 03/12/2026 |
| Responsable | Equipo de desarrollo SICA-QR (en producción: el administrador del sistema en el colegio) |
| Repositorio | GitHub, rama `sistema-completo` (despliegue automático en Render) |

**Objetivo:** que SICA-QR siga funcionando, seguro y al día durante el año escolar: datos
respaldados, errores corregidos con trazabilidad, dependencias actualizadas y el sistema adaptado a
los cambios del colegio (nuevo año, nuevas secciones, cambios de horario).

## 2. Tipos de mantenimiento

| Tipo | Qué es | Ejemplos en SICA-QR |
|---|---|---|
| **Correctivo** | Corregir fallas encontradas | Contraseñas con SHA-256 y sal fija pasaron a BCrypt (hallazgo H-01 de seguridad); el aviso de inasistencia no salía cuando el estudiante llegaba después del cierre; la respuesta 401 de Meta perdía el detalle del error |
| **Preventivo** | Evitar fallas antes de que ocurran | Tarea nocturna de mantenimiento (sección 3), respaldos diarios verificados (sección 4), rotación de logs, revisión mensual de dependencias y escaneo con OWASP ZAP |
| **Adaptativo** | Ajustar el sistema a cambios del entorno | Despliegue en la nube con Docker y variables de entorno; cookie `Secure` y cabeceras para HTTPS; actualización de la Graph API de WhatsApp (v25.0); cambio de año escolar desde la pantalla *Año escolar* |
| **Perfectivo** | Mejorar o agregar funciones | Reporte en PDF además del Excel (RF-07), confirmación por foto en el registro por DNI (RF-10), panel de monitoreo con 15 indicadores, carné con iniciales cuando no hay foto |

## 3. Mantenimiento automático dentro del sistema

`TareaMantenimiento` ejecuta `ServicioMantenimiento` **todos los días a las 2:30 a. m.** (hora de
Perú). El administrador también puede ejecutarlo desde *Monitoreo → Ejecutar mantenimiento ahora*
(queda en la auditoría).

| Paso | Qué hace | Por qué |
|---|---|---|
| 1 | Anula los avisos de WhatsApp pendientes o fallidos con más de 7 días (`sicaqr.mantenimiento.dias-avisos`) | Un aviso de hace una semana ya no le sirve al apoderado y solo llena la cola del auxiliar |
| 2 | `ANALYZE` en PostgreSQL | Mantiene al día las estadísticas para que las consultas sigan siendo rápidas al crecer los registros |
| 3 | Mide el tamaño de la base de datos y de las carpetas de fotos, documentos y logs | Planificar el espacio antes de que se llene el disco (KPI-10) |
| 4 | Anota el resultado en el log (`MANTENIMIENTO · ...`) | Trazabilidad |

Otras tareas automáticas ya existentes: cierre diario de inasistencias (cada 5 minutos de 7:00 a
17:55, días de semana), envío automático de avisos (cada 5 s) y muestra de monitoreo (cada minuto).
Los logs se rotan solos (ver `MONITOREO.md`, sección 7).

> En el plan gratuito de Render el servicio se duerme sin visitas y las tareas no corren mientras
> duerme. En la nube, ejecutar el mantenimiento a mano desde *Monitoreo* o usar UptimeRobot para
> mantenerlo despierto.

## 4. Respaldos y recuperación

**Política:**

| Elemento | Valor |
|---|---|
| Qué se respalda | Base de datos completa (pg_dump formato personalizado), fotos de los estudiantes y documentos de justificación |
| Frecuencia | Diaria, 23:00 (tarea programada de Windows) |
| Retención | 14 días en la PC (`-Dias`); una copia semanal fuera de la PC (USB o Drive del colegio) |
| Verificación | Cada respaldo se lee con `pg_restore --list` al terminar; una restauración de prueba al mes |
| Pérdida máxima aceptable (RPO) | 24 horas de datos |
| Tiempo de recuperación (RTO) | 30 minutos |
| Confidencialidad | Los respaldos tienen datos de menores (Ley N.° 29733): carpeta `respaldos/` fuera de GitHub (`.gitignore`) y copias en medios del colegio |

**Scripts** (carpeta `scripts/`):

| Script | Uso |
|---|---|
| `respaldo.ps1` | `.\scripts\respaldo.ps1` → `respaldos\sica_qr_AAAAMMDD_HHMM.backup` + `archivos_AAAAMMDD_HHMM.zip` + `respaldos.log` |
| `programar-respaldo.ps1` | `.\scripts\programar-respaldo.ps1 -GuardarClave` → tarea diaria «SICA-QR respaldo diario» a las 23:00 |
| `restaurar.ps1` | `.\scripts\restaurar.ps1 -Archivo respaldos\sica_qr_....backup` (pide escribir SI) |
| `respaldo.sh` / `restaurar.sh` | Lo mismo en Linux o macOS |
| `verificar-salud.ps1` | Comprueba `/actuator/health` y registra la disponibilidad (`-Programar`: cada 5 minutos) |

Si PowerShell no deja ejecutar scripts: `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`. Si además dice
que el archivo «no está firmado digitalmente» (pasa con archivos descargados de internet o de un zip), quitarles
la marca de descarga una sola vez: `Get-ChildItem .\scripts\*.ps1 | Unblock-File`.

**Base de datos en la nube (Render).** El plan gratuito no tiene copias de seguridad y la base
vence a los 30 días. Respaldarla desde la PC con la URL externa (*Connect → External*):

```
.\scripts\respaldo.ps1 -Conexion "postgresql://USUARIO:CLAVE@HOST/BASE?sslmode=require"
```

`pg_dump` debe ser de la misma versión de PostgreSQL que la base en la nube, o mayor.

**Prueba de restauración mensual** (no toca la base real):

```
.\scripts\restaurar.ps1 -Archivo respaldos\sica_qr_20261203_2300.backup -Base sica_qr_prueba -Crear
```

Luego, en pgAdmin, contar estudiantes y registros de `sica_qr_prueba` y compararlos con la base real;
anotar el resultado y borrar la base de prueba.

**Recuperación ante desastre** (PC dañada o base corrupta):

1. Instalar PostgreSQL y Java 21; clonar el repositorio (rama `sistema-completo`).
2. Crear la base `sica_qr` vacía y ejecutar `restaurar.ps1` con el último respaldo.
3. Descomprimir `archivos_....zip` en la carpeta del proyecto (fotos y documentos).
4. Crear `config/application.properties` con la contraseña de la base e iniciar SICA-QR.
5. Verificar con `.\scripts\verificar-salud.ps1` y en la pantalla *Monitoreo*.

## 5. Actualización de dependencias y del entorno

| Qué | Cómo | Frecuencia |
|---|---|---|
| Librerías Maven | Dependabot (`.github/dependabot.yml`) abre un pull request por cada actualización; también `.\mvnw.cmd versions:display-dependency-updates` | Mensual |
| Imagen Docker (Java 21, Maven) | Dependabot (ecosistema `docker`) | Mensual |
| Acciones de GitHub | Dependabot (ecosistema `github-actions`) | Mensual |
| Spring Boot | Actualizar la versión del `parent` en `pom.xml` dentro de la misma línea 3.5.x; planificar la migración a Spring Boot 4 | Revisar cada bimestre |
| PostgreSQL | Versión con soporte; en Render, la que ofrece el plan | Anual |
| Token de WhatsApp | El token temporal de Meta vence en 24 h; en producción usar un token de usuario del sistema | Al vencer |

**Procedimiento para cada actualización:**

1. Crear una rama (`git checkout -b actualizar-dependencias`).
2. Cambiar la versión y ejecutar `.\mvnw.cmd clean test` (todas las pruebas en verde).
3. Probar a mano el registro por QR, la consulta y el reporte.
4. Unir a `sistema-completo`; Render despliega solo. Revisar *Monitoreo* después del despliegue.
5. Anotar el cambio en `CHANGELOG.md`.

## 6. Gestión de cambios y versiones

| Práctica | Cómo se aplica |
|---|---|
| Control de versiones | Git y GitHub; ramas `main`, `sistema-completo`, `backend`, `frontend` y ramas cortas por cambio |
| Mensajes de commit | Verbo en presente y qué cambia: «Agrega reporte PDF», «Corrige aviso de inasistencia» |
| Versionado semántico | `MAYOR.MENOR.PARCHE` en `pom.xml` (1.0.0): parche = corrección, menor = función nueva compatible, mayor = cambio incompatible |
| Historial de cambios | `CHANGELOG.md` |
| Integración continua | GitHub Actions (`.github/workflows/pruebas.yml`) compila y ejecuta las pruebas en cada push y pull request |
| Despliegue | Render despliega automáticamente cada push a `sistema-completo` |
| Vuelta atrás (rollback) | En Render: *Events → Rollback* al despliegue anterior; en Git: `git revert` del commit con el problema |
| Cambios en la base de datos | Script nuevo y numerado en `bd/` (por ejemplo `bd/04_...sql`), probado primero en una copia restaurada |

## 7. Gestión de incidencias

Las incidencias se registran como *Issues* en GitHub con la plantilla
`.github/ISSUE_TEMPLATE/incidencia.md` (qué pasó, pasos, rol, fecha y hora, captura y líneas de
`logs/errores.log`).

| Severidad | Ejemplo | Atención | Solución |
|---|---|---|---|
| Crítica | No se puede registrar el ingreso; sistema caído en la franja 07:00–09:00 | Inmediata (el auxiliar sigue sin conexión: la PWA guarda las lecturas) | Mismo día |
| Alta | Reporte o consulta con datos incorrectos; avisos de WhatsApp sin salir | Mismo día | 2 días hábiles |
| Media | Una pantalla secundaria falla; mensaje confuso | 2 días hábiles | 1 semana |
| Baja | Mejora visual o sugerencia | Siguiente revisión | Según prioridad |

Cada incidencia cerrada indica la causa, la corrección (commit) y la prueba que la cubre.

## 8. Calendario de mantenimiento

| Frecuencia | Actividad | Responsable |
|---|---|---|
| Diario (automático) | Mantenimiento 2:30 a. m., respaldo 23:00, rotación de logs | Sistema |
| Diario | Revisar el panel *Monitoreo* antes y después del ingreso | Administrador |
| Semanal | Revisar `logs/errores.log`, `respaldos/respaldos.log` y copiar el último respaldo fuera de la PC | Administrador |
| Mensual | Prueba de restauración; revisar pull requests de Dependabot; escaneo OWASP ZAP; disponibilidad del mes | Responsable técnico |
| Bimestral | Revisión de usuarios activos y bloqueados; credenciales revocadas; espacio en disco | Administrador |
| Inicio del año escolar | Planificar el año en *Año escolar*, promover por sección, matricular nuevos, emitir credenciales y revisar horarios y feriados | Administrador y Dirección |
| Fin del año escolar | Respaldo completo archivado; reporte anual en PDF/Excel; retirar accesos del personal que se va | Administrador |

## 9. Verificación después de cada cambio

- [ ] `.\mvnw.cmd clean test` en verde (o el check de GitHub Actions).
- [ ] Inicio de sesión con cada rol.
- [ ] Registro por QR y por DNI con confirmación de la foto.
- [ ] Consulta del día y descarga del reporte en Excel y PDF.
- [ ] Pantalla *Monitoreo* en *Operativo* y `/actuator/health` en `UP`.
- [ ] Sin errores nuevos en `logs/errores.log`.
- [ ] `CHANGELOG.md` actualizado.

## 10. Datos personales y retención

Los datos son de menores de edad (Ley N.° 29733). En el mantenimiento:

- Nada se borra físicamente desde el sistema: las bajas cambian el estado (retirado, trasladado,
  credencial revocada) y conservan el historial.
- Las fotos y documentos se guardan fuera de la carpeta pública y fuera de GitHub.
- Los respaldos se tratan con la misma reserva que la base: nunca en el repositorio ni en correos.
- Al terminar el uso del sistema o a pedido del apoderado, la dirección decide la eliminación de los
  datos según la normativa; el procedimiento se hace en la base con un respaldo previo.

## 11. Evidencias para el informe

1. Pantalla *Monitoreo* con el bloque *Mantenimiento preventivo* después de *Ejecutar mantenimiento ahora*.
2. Consola de `respaldo.ps1` y el archivo `respaldos\respaldos.log`.
3. Programador de tareas de Windows con «SICA-QR respaldo diario».
4. Restauración de prueba en `sica_qr_prueba` (pgAdmin con las tablas y el conteo).
5. GitHub: pestaña *Actions* con las pruebas en verde, `CHANGELOG.md` y la plantilla de incidencias.
6. Panel **Testing** con `ServicioMantenimientoTest` en verde.
