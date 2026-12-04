# SICA-QR · Plan de monitoreo (avance 90 %)

## 1. Información general

| Campo | Valor |
|---|---|
| Proyecto | SICA-QR: Sistema web progresivo de control de asistencia escolar mediante código QR |
| Institución | I.E. N.° 14762 «Luciano Castillo Colonna», La Huaca, Paita, Piura |
| Versión del sistema | 1.0.0 (plan de monitoreo v1.0) |
| Fecha | 03/12/2026 |
| Responsable | Equipo de desarrollo SICA-QR, Curso Integrador I: Sistemas – Software (UTP Piura) |
| Ambientes | Local (PC del colegio con PostgreSQL) y nube (Render: servicio web Docker + PostgreSQL) |

## 2. Objetivo y alcance

Saber en todo momento si SICA-QR está disponible y responde a tiempo, sobre todo en la franja de
ingreso (07:00 a 09:00), y detectar los problemas antes de que los note el auxiliar en la puerta.
Las metas salen de los requisitos no funcionales del informe:

| Requisito | Meta que se vigila |
|---|---|
| RNF-01 Rendimiento del registro | El 95 % de los registros responde en 3 s o menos |
| RNF-02 Capacidad de procesamiento | 20 registros por minuto en un punto de escaneo sin degradación |
| RNF-03 Disponibilidad | 99 % del horario de control de asistencia |
| RNF-04 Seguridad | Las métricas técnicas solo las ve el administrador |

Alcance: la aplicación (API, tareas programadas), la base de datos, la JVM y la máquina donde corre.
La red del colegio y los celulares de los auxiliares quedan fuera; el modo sin conexión de la PWA
cubre esas caídas (RF-03).

## 3. Arquitectura del monitoreo

```
                ┌──────────────────────────── SICA-QR (Spring Boot) ────────────────────────────┐
 Celular / PC ─▶│ FiltroMonitoreo ─▶ API   ·   ServicioMonitoreo (muestra cada minuto, 24 h)    │
                │       │                              │                                         │
                │       ▼                              ▼                                         │
                │  Micrometer ─▶ /actuator/prometheus  /api/admin/monitoreo ─▶ pantalla Monitoreo│
                │  Actuator   ─▶ /actuator/health  /metrics  /loggers  /info                     │
                │  Logback    ─▶ logs/sicaqr.log · logs/sicaqr.json (ECS) · logs/errores.log     │
                └───────────────────────────────────────────────────────────────────────────────┘
                     ▲ /actuator/health                         ▲ /actuator/prometheus (opcional)
          verificar-salud.ps1 (cada 5 min)                Prometheus ─▶ Grafana
          o UptimeRobot (externo)                         (logs JSON ─▶ ELK, opcional)
```

| Componente | Clase o archivo | Qué hace |
|---|---|---|
| Medición de peticiones | `monitoreo/FiltroMonitoreo.java` | Mide el tiempo y el resultado (2xx, 4xx, 5xx) de cada petición a `/api/**`; anota en el log las que tardan más de 2 s |
| Usuarios conectados | `monitoreo/ContadorSesiones.java` | Cuenta las sesiones abiertas y el máximo simultáneo |
| Recursos | `monitoreo/MedicionSistema.java` | CPU, memoria (heap), disco, hilos y tiempo activo con JMX |
| Indicadores | `monitoreo/ServicioMonitoreo.java` | Toma una muestra por minuto, guarda 24 h y calcula los 15 KPI |
| Tarea | `monitoreo/TareaMonitoreo.java` | Ejecuta la muestra cada 60 s (`sicaqr.monitoreo.intervalo-ms`) |
| API | `controlador/MonitoreoControlador.java` | `GET /api/admin/monitoreo`, prueba de logs y mantenimiento |
| Pantalla | `monitoreo.html` + `js/monitoreo.js` | Dashboard con KPI, gráficos y últimas mediciones (Administrador y Dirección) |
| Métricas estándar | Spring Boot Actuator + Micrometer | `/actuator/health`, `/actuator/metrics`, `/actuator/prometheus`, `/actuator/loggers` |
| Logs | `logback-spring.xml` | Texto, JSON (Elastic Common Schema), errores y auditoría |

## 4. Indicadores clave (KPI)

| Código | Indicador | Fórmula / fuente | Meta | Frecuencia | Requisito |
|---|---|---|---|---|---|
| KPI-01 | Tiempo medio de respuesta de la API | Suma de tiempos / peticiones del último minuto (`FiltroMonitoreo`) | ≤ 1000 ms | 1 min | RNF-01 |
| KPI-02 | Percentil 95 del tiempo de respuesta | El 95 % de las peticiones de la última hora respondió en este tiempo o menos | ≤ 3000 ms | 1 min | RNF-01 |
| KPI-03 | Transacciones por minuto | Peticiones a la API en el último minuto y máximo de las 24 h | Informativo (capacidad ≥ 20 registros/min) | 1 min | RNF-02 |
| KPI-04 | Usuarios concurrentes | Sesiones activas y máximo simultáneo (`ContadorSesiones`) | Informativo | En tiempo real | — |
| KPI-05 | Tasa de errores del servidor | Respuestas 5xx / peticiones de la última hora × 100 | ≤ 1 % | 1 min | RNF-03 |
| KPI-06 | Base de datos | Tiempo de `SELECT 1` contra PostgreSQL; «Sin respuesta» si falla | ≤ 200 ms | 1 min | RNF-03 |
| KPI-07 | Disponibilidad (24 h) | Minutos con la base de datos disponible / minutos medidos × 100 | ≥ 99 % | 1 min | RNF-03 |
| KPI-08 | Uso de CPU | Carga de CPU del proceso Java (`OperatingSystemMXBean`) | ≤ 80 % | 1 min | — |
| KPI-09 | Uso de memoria | Heap usado / heap máximo × 100 | ≤ 85 % | 1 min | — |
| KPI-10 | Espacio libre en disco | Espacio libre / total de la unidad donde corre el sistema | ≥ 10 % | En cada consulta | — |
| KPI-11 | Errores en el log | Mensajes de nivel ERROR en la última hora (métrica `logback.events`) | 0 | 1 min | — |
| KPI-12 | Conexiones a la base de datos | Conexiones en uso del pool HikariCP / máximo | Informativo | En cada consulta | — |
| KPI-13 | Ingresos registrados hoy | (Puntuales + tardanzas) / matriculados activos | Informativo | En cada consulta | RF-01 |
| KPI-14 | Avisos de WhatsApp fallidos hoy | Avisos FALLIDA y PENDIENTE creados hoy | 0 fallidos | En cada consulta | RF-09 |
| KPI-15 | Tiempo activo | Tiempo desde el último arranque e hilos de la JVM | Informativo | En cada consulta | — |

**Estado general** del panel: *Operativo* (todo en meta), *Con alertas* (algún KPI fuera de meta) o
*Sin base de datos* (PostgreSQL no responde: el registro de ingreso no puede guardar).

## 5. Métricas

### 5.1 Métricas de rendimiento

| Métrica | Dónde se ve | Nombre en Prometheus |
|---|---|---|
| Tiempo de respuesta (media y p95) | KPI-01, KPI-02, gráfico «Tiempo de respuesta» | `sicaqr_api_peticiones_seconds{quantile="0.95"}`, `http_server_requests_seconds` |
| Transacciones por minuto | KPI-03, gráfico «Transacciones por minuto» | `rate(sicaqr_api_peticiones_seconds_count[1m]) * 60` |
| Usuarios concurrentes | KPI-04, gráfico «Usuarios conectados» | `tomcat_sessions_active_current_sessions` |
| Errores por resultado | KPI-05 | `sicaqr_api_peticiones_seconds_count{resultado="error"}` |

### 5.2 Métricas de salud

| Métrica | Dónde se ve | Nombre en Prometheus / Actuator |
|---|---|---|
| Estado general | Franja superior del panel, `/actuator/health` | `UP` / `DOWN` (base de datos, disco, aplicación) |
| Disponibilidad | KPI-07, `logs/disponibilidad.csv` (verificar-salud.ps1) | `up` (Prometheus) |
| CPU | KPI-08, gráfico «Uso de CPU y memoria» | `process_cpu_usage`, `system_cpu_usage` |
| Memoria | KPI-09, mismo gráfico | `jvm_memory_used_bytes{area="heap"}`, `jvm_memory_max_bytes` |
| Disco | KPI-10 | `disk_free_bytes`, `disk_total_bytes` |
| Base de datos | KPI-06, KPI-12 | `hikaricp_connections_active`, `hikaricp_connections_max` |
| Errores registrados | KPI-11 | `logback_events_total{level="error"}` |

## 6. Umbrales y alertas

| Condición | Nivel en el log | Dónde aparece | Acción |
|---|---|---|---|
| PostgreSQL no responde | ERROR «MONITOREO · La base de datos no responde» | Panel: *Sin base de datos* | Revisar el servicio de PostgreSQL (local) o el estado de la base en Render |
| Base de datos tarda más de 200 ms | WARN | KPI-06 en ámbar | Revisar carga y ejecutar el mantenimiento (ANALYZE) |
| CPU > 80 % | WARN «Uso de CPU alto» | KPI-08 en ámbar | Ver qué proceso consume; en la nube, considerar una instancia mayor |
| Memoria > 85 % | WARN «Memoria alta» | KPI-09 en ámbar | Reiniciar en horario sin clases; revisar fugas con VisualVM |
| Media de respuesta > 1000 ms en un minuto | WARN «Respuesta lenta» | KPI-01 en ámbar | Revisar las peticiones lentas en `logs/errores.log` |
| Una petición tarda más de 2 s | WARN «Petición lenta: GET /api/... tardó ... ms» | `logs/errores.log` | Identificar la ruta y optimizar la consulta |
| Errores 5xx > 1 % | ERROR del manejador de errores | KPI-05 en ámbar | Revisar el detalle técnico en `logs/sicaqr.log` |
| Aviso de WhatsApp fallido | WARN del envío automático | KPI-14 en ámbar | Revisar el token de Meta o el número del apoderado (pantalla Avisos) |
| `/actuator/health` no responde | — | `logs/disponibilidad.csv` con `DOWN` | Reiniciar el servicio; en Render revisar *Logs* y *Events* |

Cada 15 minutos se anota además una línea INFO con el resumen (CPU, memoria, peticiones, tiempo
medio, usuarios y base de datos), útil para revisar el comportamiento a lo largo del día.

## 7. Implementación de logs

| Archivo | Contenido | Formato | Rotación |
|---|---|---|---|
| Consola | Todo desde INFO | Texto corto | — (en la nube: pestaña *Logs* de Render) |
| `logs/sicaqr.log` | Todo desde INFO | `fecha nivel [hilo] clase - mensaje` | Diaria y a los 10 MB; 30 días; máximo 500 MB |
| `logs/sicaqr.json` | Lo mismo, una línea JSON por evento | Elastic Common Schema (ECS), listo para ELK | Diaria y a los 10 MB; 14 días; máximo 300 MB |
| `logs/errores.log` | Solo WARN y ERROR | Texto, con la traza de la excepción | Diaria; 90 días |
| `logs/auditoria.log` | Quién hizo qué (también en la tabla `auditoria`) | `fecha | usuario | operación | tabla | detalle | ip` | Diaria; 90 días |

Niveles usados: **ERROR** (falla que requiere atención), **WARN** (algo fuera de lo normal:
petición lenta, memoria alta, aviso no enviado), **INFO** (arranque, cierre diario, mantenimiento,
resumen de monitoreo) y **DEBUG** (solo en desarrollo).

Ejemplo de `logs/sicaqr.log`:

```
2026-12-03 18:42:10.512 INFO  [scheduling-1] p.e.u.s.monitoreo.ServicioMonitoreo - MONITOREO · CPU 9.4 % · memoria 41.2 % · 27 peticiones/min · 52 ms de media · 3 usuarios · BD 4 ms
2026-12-03 18:43:02.871 WARN  [http-nio-8080-exec-4] p.e.u.s.monitoreo.FiltroMonitoreo - Petición lenta: GET /api/reportes/asistencia tardó 2315 ms (respuesta 200)
2026-12-03 18:44:15.003 ERROR [http-nio-8080-exec-7] p.e.u.s.monitoreo.ServicioMonitoreo - PRUEBA DE MONITOREO · mensaje de nivel ERROR generado por admin
java.lang.IllegalStateException: Excepción simulada para la prueba de monitoreo
```

Ejemplo de `logs/sicaqr.json` (una línea por evento):

```json
{"@timestamp":"2026-12-03T23:44:15.003Z","log":{"level":"ERROR","logger":"pe.edu.utp.sicaqr.monitoreo.ServicioMonitoreo"},"process":{"thread":{"name":"http-nio-8080-exec-7"}},"service":{"name":"SICA-QR"},"message":"PRUEBA DE MONITOREO · mensaje de nivel ERROR generado por admin","error":{"type":"java.lang.IllegalStateException","message":"Excepción simulada para la prueba de monitoreo"},"ecs":{"version":"8.11"}}
```

**Cambiar el nivel sin reiniciar** (administrador con sesión iniciada, desde la consola del
navegador en la misma pestaña del sistema):

```js
fetch('/actuator/loggers/pe.edu.utp.sicaqr', { method: 'POST', headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ configuredLevel: 'DEBUG' }) })
```

## 8. Dashboard de monitoreo

**Pantalla propia** (menú *Monitoreo*, Administrador y Dirección): franja de estado general, los
15 KPI agrupados en *Rendimiento*, *Salud del sistema* y *Servicio en el colegio* (verde: en meta;
ámbar: alerta), cuatro gráficos de la última hora (transacciones por minuto, tiempo de respuesta
media y p95, CPU y memoria, usuarios conectados) y la tabla de las últimas mediciones. Se actualiza
cada 15 segundos. El administrador tiene además los botones de las pruebas del monitoreo y del
mantenimiento.

**Grafana (opcional, en la PC local).** `/actuator/prometheus` solo responde al administrador o a
programas de la misma máquina, así que Prometheus se instala en la misma PC que SICA-QR:

1. Descargar Prometheus para Windows desde <https://prometheus.io/download/> y descomprimirlo.
2. Reemplazar su `prometheus.yml` por:

   ```yaml
   global:
     scrape_interval: 15s
   scrape_configs:
     - job_name: sica-qr
       metrics_path: /actuator/prometheus
       static_configs:
         - targets: ['localhost:8080']
   ```

3. Ejecutar `prometheus.exe` y abrir <http://localhost:9090> → *Status → Targets*: `sica-qr` en `UP`.
4. Instalar Grafana (<https://grafana.com/grafana/download?platform=windows>), abrir
   <http://localhost:3000>, agregar Prometheus (`http://localhost:9090`) como fuente de datos e
   importar el tablero **4701 (JVM Micrometer)**. Paneles propios sugeridos:
   `rate(sicaqr_api_peticiones_seconds_count[1m]) * 60` (transacciones/min) y
   `sicaqr_api_peticiones_seconds{quantile="0.95"}` (p95).

## 9. Herramientas

| Herramienta | Uso en SICA-QR | Estado |
|---|---|---|
| Spring Boot Actuator | Estado de salud, métricas, niveles de log e información del sistema | Implementado |
| Micrometer + formato Prometheus | Métricas de la JVM, HTTP, HikariCP, Logback y las propias (`sicaqr_api_peticiones`) | Implementado |
| Panel de monitoreo propio | KPI, gráficos y pruebas, sin instalar nada | Implementado |
| Logback | Logs en texto, JSON ECS, errores y auditoría, con rotación | Implementado |
| `scripts/verificar-salud.ps1` | Monitoreo externo de disponibilidad cada 5 minutos (CSV) | Implementado |
| `scripts/PruebaCarga.java` | Simulación de carga y medición de rendimiento | Implementado |
| Prometheus + Grafana | Historial largo y tableros | Opcional (sección 8) |
| ELK (Elasticsearch, Logstash, Kibana) | Búsqueda en logs: `logs/sicaqr.json` ya tiene el formato ECS | Compatible, no desplegado |
| Render (Metrics, Logs, Events) | CPU, memoria y logs del servicio en la nube | Disponible en la nube |
| UptimeRobot | Revisa `/actuator/health` cada 5 minutos desde internet y avisa por correo; además evita que el plan gratuito de Render se duerma | Opcional |
| Monitor de rendimiento de Windows (`perfmon`) / Administrador de tareas | CPU, memoria y disco de la PC del colegio | Herramienta del sistema |
| `top` / `htop` | Lo mismo en Linux (servidor) | Herramienta del sistema |
| VisualVM / JConsole | Memoria e hilos de la JVM en detalle (JMX) | Herramienta del JDK |

## 10. Pruebas del monitoreo

| Prueba | Cómo se ejecuta | Resultado esperado | Verificación automática | Resultado |
|---|---|---|---|---|
| Generar log INFO | Monitoreo → *Generar log INFO* | Línea INFO «PRUEBA DE MONITOREO» en consola, `sicaqr.log` y `sicaqr.json` | `ServicioMonitoreoTest` · logDePrueba | Correcto |
| Generar log ERROR | Monitoreo → *Generar log ERROR* | Línea ERROR con la traza en `sicaqr.log`, `errores.log` y JSON; KPI-11 pasa a alerta | `ServicioMonitoreoTest` · logDePrueba, erroresEnElLog | Correcto |
| Simular carga | `java scripts/PruebaCarga.java http://localhost:8080 admin CLAVE 300 10` | Sube KPI-03; p95 ≤ 3000 ms y errores ≤ 1 % («CORRECTO») | `FiltroMonitoreoTest` · cuentaPeticiones, percentil95 | Correcto |
| Monitorear memoria | Ver KPI-09 y el gráfico durante la carga | Memoria entre 0 y el máximo, alerta si supera el 85 % | `MedicionSistemaTest` · memoria | Correcto |
| Alertas por umbral | CPU al 95 % y 2 errores de 10 (dobles de prueba) | KPI-05 y KPI-08 en alerta, estado *Con alertas* y WARN en el log | `ServicioMonitoreoTest` · alertas | Correcto |
| Caída de la base de datos | Detener PostgreSQL con el sistema encendido | Estado *Sin base de datos*, KPI-06 «Sin respuesta», ERROR en el log, `/actuator/health` en `DOWN` | `ServicioMonitoreoTest` · baseDeDatosCaida | Correcto |
| Petición lenta | Petición de más de 2 s | WARN «Petición lenta» | `FiltroMonitoreoTest` · peticionLenta | Correcto |
| Historial de 24 h | 1500 muestras | Se conservan 1440 | `ServicioMonitoreoTest` · historial24Horas | Correcto |
| Permisos | Docente o auxiliar piden el monitoreo; dirección pide la prueba de logs | 403 | `PermisosPorRolTest` · monitoreo | Correcto |
| Disponibilidad externa | `.\scripts\verificar-salud.ps1 -Url https://sica-qr.onrender.com` | `UP` y porcentaje acumulado | Manual | Por capturar |

## 11. Procedimiento de revisión

| Cuándo | Quién | Qué revisar |
|---|---|---|
| Cada día de clases, 06:50 | Administrador | Panel en *Operativo*; si la nube estaba dormida, abrir el sistema para despertarlo antes de las 07:00 |
| Cada día, 09:15 | Administrador | KPI-02 (p95) y KPI-05 de la franja de ingreso; KPI-14 avisos fallidos |
| Cada semana | Responsable técnico | `logs/errores.log`, `logs/disponibilidad.csv` y espacio en disco |
| Cada mes | Equipo | Disponibilidad del mes frente al RNF-03 (≤ 12 minutos fuera de servicio en la franja), prueba de carga y ajuste de umbrales |

## 12. Evidencias para el informe

1. Pantalla *Monitoreo* con el estado general, los KPI y los gráficos (después de la prueba de carga).
2. Consola con el resultado de `PruebaCarga.java`.
3. `logs/sicaqr.log`, `logs/sicaqr.json` y `logs/errores.log` con los mensajes de prueba INFO y ERROR.
4. `/actuator/health` y `/actuator/prometheus` abiertos con la sesión del administrador.
5. Panel **Testing** de VS Code con `FiltroMonitoreoTest`, `ServicioMonitoreoTest` y `MedicionSistemaTest` en verde.
6. (Opcional) Prometheus *Targets* en `UP` y el tablero de Grafana.
