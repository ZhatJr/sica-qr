# SICA-QR

**Sistema de Control de Asistencia Escolar mediante Código QR**
I.E. N.° 14762 "Luciano Castillo Colonna" · C.P. Miraflores, La Huaca, Paita, Piura

Curso Integrador I: Sistemas – Software · Universidad Tecnológica del Perú, Filial Piura
Docente: Mg. Ing. Richard Doann Asencios Vilchez

---

## 1. Avance actual (100 % · sistema completo, pruebas, seguridad, despliegue, monitoreo y mantenimiento)

| RF | Funcionalidad | Estado |
|---|---|---|
| RF-12 | Inicio de sesión por rol, cambio de contraseña obligatorio y bitácora de auditoría | Implementado |
| RF-11 | Emisión y revocación de credenciales QR; carné impreso con foto | Implementado |
| RF-01 | Registro de ingreso por código QR, con la foto del estudiante en pantalla | Implementado |
| RF-02 | Clasificación automática con horario por nivel (inicial, primaria, secundaria) | Implementado |
| RF-03 | Registro sin conexión, con corrección del reloj del celular | Implementado |
| RF-04 | Consulta por sección y fechas, historial por alumno y panel con gráficos | Implementado |
| RF-05, RF-06 | Justificaciones: lista «Por justificar» que arma el sistema; el auxiliar registra con el sustento y la dirección, el administrador o el tutor aprueban o rechazan (si registra la dirección o el administrador, queda aprobada en el acto) | Implementado |
| RF-09 | Avisos al apoderado por WhatsApp: automáticos con la Cloud API de Meta (ingreso, tardanza, inasistencia y alertas) o, sin ella, desde el celular del colegio con un enlace wa.me | Implementado |
| RF-07 | Reporte de asistencia en Excel y en PDF, con los mismos totales | Implementado |
| RF-08, RF-09 | Alertas por acumulación en el mes y su seguimiento | Implementado |
| RF-10 | Registro manual de contingencia por DNI: el auxiliar confirma con la foto y los datos del estudiante | Implementado |
| — | Inasistencia automática al cierre del día (hora de corte + 15 min) | Implementado |
| — | Administración: usuarios, estudiantes y apoderados, tutores, horario, calendario y año escolar | Implementado |
| — | Monitoreo: Actuator, Micrometer/Prometheus, logs en texto y JSON, pantalla con 15 KPI ([MONITOREO.md](MONITOREO.md)) | Implementado |
| — | Mantenimiento: tarea nocturna, respaldos y restauración, CI y Dependabot ([MANTENIMIENTO.md](MANTENIMIENTO.md)) | Implementado |

Seguridad: [SEGURIDAD.md](SEGURIDAD.md) · Despliegue en la nube: [DESPLIEGUE.md](DESPLIEGUE.md) ·
Cambios por versión: [CHANGELOG.md](CHANGELOG.md)

## 2. Tecnologías

| Componente | Tecnología |
|---|---|
| Backend y API REST | Java 21+ · Spring Boot 3.5 |
| Seguridad | Spring Security (permisos por rol, BCrypt, cabeceras de seguridad) |
| Base de datos | PostgreSQL (18 tablas) |
| Interfaz | HTML, CSS y JavaScript · PWA instalable · Chart.js (gráficos del panel) |
| Códigos QR | ZXing (generación en el servidor) · html5-qrcode (lectura con la cámara) |
| Librerías del curso | Apache POI · OpenPDF · Google Guava · Apache Commons Lang · Logback |
| Monitoreo | Spring Boot Actuator · Micrometer (formato Prometheus) · Logback (texto y JSON ECS) |
| Despliegue | Docker · Render (servicio web + PostgreSQL) · GitHub Actions (pruebas) |

## 3. Pantallas (capa Vista)

Están en `src/main/resources/static`. Cada pantalla es un HTML con su archivo JavaScript,
que llama a la API REST. El menú se arma según el rol de la sesión (TABLA 25 del informe).

| Ventana | Archivo | Rol | Qué hace |
|---|---|---|---|
| V01 Inicio de sesión | `index.html` | Todos | Login con mensaje genérico y bloqueo al quinto intento |
| V02 Panel principal | `panel.html` | Todos | Indicadores del día, accesos según el rol y asistencia por sección |
| V03 Credenciales QR | `credenciales.html` | Administrador | Emitir, revocar e imprimir credenciales |
| V04 Registro de ingreso | `registro.html` | Auxiliar | Lectura del QR con la cámara, registro por DNI con confirmación por foto y cola sin conexión |
| V05 Consulta de asistencia | `consulta.html` | Todos | Filtros por sección, fechas y estado; reporte en Excel o PDF; corrección de registros (administrador) |
| V05 Historial por alumno | `historial.html` | Todos | Calendario del mes y gráfico por mes de un estudiante |
| V06 Avisos por WhatsApp | `notificaciones.html` | Administrador, Auxiliar | Modo de envío (automático o manual), cola de avisos que no salieron solos y bitácora de envíos |
| V07 Justificaciones | `justificaciones.html` | Auxiliar, Dirección y Administrador (registran); Dirección, Administrador y Tutor (revisan) | «Por justificar» con las faltas dentro del plazo, documento de sustento y bandeja de pendientes |
| V08 Alertas | `alertas.html` | Docente, Dirección | Alertas del mes y su seguimiento |
| V09 Usuarios | `usuarios.html` | Administrador | Cuentas, contraseña temporal, desbloqueo |
| V10 Estudiantes | `estudiantes.html` | Administrador | Matrícula, apoderado, consentimiento, foto, retiro o traslado |
| V11 Secciones y tutores | `tutores.html` | Administrador | Secciones a cargo de cada docente |
| V12 Horario y calendario | `configuracion.html` | Administrador | Horario por nivel, umbrales, feriados y cierre manual del día |
| V13 Auditoría | `auditoria.html` | Administrador, Dirección | Bitácora de operaciones |
| V14 Año escolar | `anio-escolar.html` | Administrador | Planificar el año nuevo, promover por sección (con «Quitar» para corregir), cancelar la planificación y activarlo |
| V15 Monitoreo | `monitoreo.html` | Administrador, Dirección | Estado general, 15 KPI, gráficos de la última hora; pruebas de logs y mantenimiento (administrador) |
| — Mi contraseña | `cuenta.html` | Todos | Cambio de contraseña |
| — Aviso de privacidad | `privacidad.html` | Público | Ley N.° 29733 |

**Seguridad en la vista:** todo dato que viene de la base se escapa antes de mostrarse
(función `esc()` en `js/comun.js`), lo que evita ataques XSS. Ocultar una opción del menú
no basta: el servidor vuelve a verificar el rol en cada petición.

## 4. Arquitectura

El sistema aplica el patrón **MVC** sobre una arquitectura en capas:

```
 Pantallas HTML/CSS/JS  (VISTA)
        │   peticiones GET / POST / PUT  (JSON)
        ▼
 controlador/   @RestController  ─ recibe la petición y responde   (CONTROLADOR)
        │
        ▼
 servicio/      reglas del negocio: clasificar, emitir, validar
        │
        ▼
 repositorio/   interfaces DAO (JpaRepository) ─ acceso a datos
        │
        ▼
 modelo/        18 entidades @Entity, una por tabla              (MODELO)
        │
        ▼
 PostgreSQL
```

### Paquetes

| Paquete | Contenido |
|---|---|
| `modelo` | 18 entidades, una por cada tabla, con las mismas columnas |
| `repositorio` | 18 interfaces DAO |
| `servicio` | Interfaces y sus implementaciones con las reglas del negocio |
| `controlador` | API REST |
| `dto` | Objetos que viajan entre la API y las pantallas |
| `seguridad` | Spring Security (`ConfiguracionSeguridad`), usuario autenticado y manejo de errores |
| `monitoreo` | Medición de peticiones, recursos y sesiones; KPI; tareas de monitoreo y mantenimiento |

### Principios SOLID

| Principio | Dónde |
|---|---|
| **S** · Responsabilidad única | `ServicioAsistenciaImpl` solo maneja asistencia. La regla puntual/tardanza está en `ClasificadorAsistencia`, el cifrado en `UtilClave` y la bitácora en `ServicioAuditoria`. |
| **O** · Abierto/cerrado | `ServicioReporte` lo implementan `ServicioReporteExcel` y `ServicioReportePdf`. El controlador recibe la lista de implementaciones y elige por el formato pedido: el PDF se agregó sin tocar el Excel ni el controlador. |
| **I** · Segregación de interfaces | `ServicioAsistencia`, `ServicioCredencial` y `ServicioSeguimiento` están separadas por responsabilidad. |
| **D** · Inversión de dependencias | Los controladores reciben interfaces por el constructor, nunca crean sus dependencias con `new`. |

### Patrón DAO

```java
@Repository
public interface CredencialRepositorio extends JpaRepository<Credencial, Long> {
    // Lo que se usa al escanear: buscar la credencial por el token leído
    Optional<Credencial> findByTokenUuidAndEstado(UUID tokenUuid, String estado);
}
```

El servicio no escribe SQL: le pide los datos a la interfaz y Spring genera la consulta.

## 5. Librerías Java

| Librería | Uso | Archivo |
|---|---|---|
| **Apache POI** | Genera el reporte de asistencia en Excel, con totales y el estado en color | `ServicioReporteExcel.java` |
| **OpenPDF** | Genera el mismo reporte en PDF (A4 horizontal, encabezado repetido y número de página) | `ServicioReportePdf.java` |
| **Google Guava** | `Preconditions` para validar parámetros y `Hashing.sha256()` para reconocer las contraseñas con el formato anterior y migrarlas a BCrypt | `UtilClave.java` |
| **Apache Commons Lang** | `StringUtils` para validar DNI, campos vacíos y motivos | `ServicioAsistenciaImpl.java`, `ServicioAutenticacionImpl.java`, `ServicioCredencialImpl.java` |
| **Logback** | Logs de la aplicación en texto (`logs/sicaqr.log`) y JSON (`logs/sicaqr.json`), errores (`logs/errores.log`) y bitácora de auditoría (`logs/auditoria.log`), con rotación diaria | `logback-spring.xml`, `ServicioAuditoria.java` |

## 6. Seguridad

| Riesgo | Medida |
|---|---|
| Robo de contraseñas | Se guardan con **BCrypt** (sal distinta por contraseña, costo 10). Las cuentas con el hash anterior (SHA-256) se migran solas al iniciar sesión |
| Fuerza bruta | La cuenta se bloquea al quinto intento fallido |
| Descubrir qué usuarios existen | Mismo mensaje para usuario inexistente y contraseña incorrecta |
| Acceso a módulos de otro rol | Spring Security verifica el rol antes de llegar al controlador (401 / 403); las rutas de la API no definidas se bloquean |
| Exposición de datos del menor | El QR contiene solo un UUID aleatorio, sin nombre ni DNI (Ley N.° 29733) |
| Datos del menor sin autorización | No se registra al estudiante sin el consentimiento firmado del apoderado; hay aviso de privacidad |
| Docente que ve otras secciones | El servidor filtra la asistencia, el historial y las alertas por las secciones asignadas |
| Foto del estudiante | Se guarda fuera de la carpeta pública y solo la ven el administrador y el auxiliar |
| Certificados médicos de las justificaciones | Se guardan fuera de la carpeta pública; el docente solo ve los de sus secciones |
| Contraseña temporal | Las cuentas nuevas o restablecidas deben cambiarla al entrar (8+ caracteres, letras y números) |
| Credencial perdida | Se revoca y deja de funcionar al instante |
| SQL Injection | No se arma SQL con texto: los repositorios usan consultas con parámetros |
| XSS (código en un formulario) | Las pantallas muestran los datos escapados y la cabecera `Content-Security-Policy` solo permite scripts del propio sitio |
| Clickjacking y otras cabeceras | `X-Frame-Options: DENY`, `frame-ancestors 'none'`, `X-Content-Type-Options`, `Referrer-Policy` y `Permissions-Policy` (solo la cámara) |
| Conexión sin cifrar | En la nube: HTTPS del proveedor, cookie `Secure` (`COOKIE_SEGURA=true`) y `Strict-Transport-Security` |
| Robo de sesión | Se crea una sesión nueva al iniciar sesión; expira a los 30 minutos; cookie `HttpOnly` y `SameSite=Strict` |
| Contraseña de la BD publicada en GitHub | Va en `config/application.properties`, que está en `.gitignore` |
| Errores que revelan la base de datos | El usuario recibe un mensaje genérico; el detalle solo va al log |
| Falta de trazabilidad | Toda acción importante queda en la tabla `auditoria` y en `logs/auditoria.log` |
| Métricas técnicas expuestas | `/actuator/health` solo dice `UP`/`DOWN` sin sesión; las métricas, los logs y el detalle solo para el administrador (`/actuator/prometheus` también desde la misma máquina, para Prometheus) |

## 7. API REST

| Método | Ruta | Rol | RF |
|---|---|---|---|
| POST | `/api/auth/login` · `/api/auth/logout` | Todos | RF-12 |
| GET | `/api/auth/sesion` | Todos | RF-12 |
| PUT | `/api/auth/clave` | Todos | RF-12 |
| GET | `/api/estudiantes` | Administrador | RF-11 |
| POST | `/api/credenciales` | Administrador | RF-11 |
| PUT | `/api/credenciales/{id}/revocar` | Administrador | RF-11 |
| GET | `/api/credenciales/{token}/qr` | Administrador | RF-11 |
| GET | `/api/estudiantes/{id}/foto` | Administrador, Auxiliar | RF-01 |
| DELETE | `/api/admin/estudiantes/{id}/foto` | Administrador | RF-11 |
| POST | `/api/asistencias/qr` | Auxiliar | RF-01, RF-02, RF-03 |
| GET | `/api/asistencias/dni/{dni}` | Auxiliar (verificación con la foto) | RF-10 |
| POST | `/api/asistencias/dni` | Auxiliar | RF-10 |
| GET | `/api/asistencias` · `/api/asistencias/historial` | Todos (el docente, solo sus secciones) | RF-04 |
| PUT | `/api/asistencias/{id}` | Administrador (corrección) | RF-04 |
| POST | `/api/asistencias/cierre` | Administrador (cierre manual) | RF-02 |
| GET | `/api/reportes/asistencia?formato=xlsx` o `pdf` | Administrador, Docente, Dirección | RF-07 |
| GET | `/api/panel/resumen` · `/tendencia` · `/secciones` | Todos | RF-04 |
| GET | `/api/secciones` | Todos | — |
| GET | `/api/justificaciones` · `/api/justificaciones/{id}/documento` | Todos (el docente, solo sus secciones) | RF-05 |
| GET | `/api/justificaciones/por-justificar` | Auxiliar, Dirección, Administrador | RF-05 |
| POST | `/api/justificaciones` (con el documento) | Auxiliar, Dirección, Administrador | RF-05 |
| PUT | `/api/justificaciones/{id}/revision` | Dirección, Administrador, Tutor de la sección | RF-06 |
| GET | `/api/alertas` | Docente, Dirección | RF-08 |
| PUT | `/api/alertas/{id}/seguimiento` | Docente, Dirección | RF-09 |
| GET | `/api/notificaciones` | Administrador, Auxiliar | RF-06 |
| GET | `/api/notificaciones/envio` | Administrador, Auxiliar | RF-09 |
| PUT | `/api/notificaciones/descartar` | Administrador, Auxiliar | RF-09 |
| PUT | `/api/notificaciones/{id}/envio` | Administrador, Auxiliar | RF-06 |
| GET · POST · PUT | `/api/admin/usuarios` · `/estudiantes` · `/asignaciones` · `/configuracion` · `/calendario` · `/periodos` | Administrador | — |
| GET | `/api/admin/auditoria` | Administrador, Dirección | RF-12 |
| GET | `/api/admin/monitoreo` | Administrador, Dirección | Monitoreo |
| POST | `/api/admin/monitoreo/prueba-log?nivel=` · GET/POST `/api/admin/monitoreo/mantenimiento` | Administrador | Monitoreo y mantenimiento |
| GET | `/actuator/health` | Público (solo el estado) | Monitoreo |
| GET | `/actuator/prometheus` · `/metrics` · `/info` · `/loggers` | Administrador | Monitoreo |

No hay rutas DELETE: en SICA-QR nada se borra físicamente. Las bajas se hacen
cambiando el estado (por ejemplo, la credencial pasa a REVOCADA), para conservar
el historial.

## 8. Cómo ejecutarlo

**Requisitos:** Java 21 o superior, PostgreSQL y VS Code con *Extension Pack for Java*.

1. **Base de datos.** En PostgreSQL, crear la base `sica_qr` y ejecutar en ella, en este orden,
   `bd/01_SICA_QR_estructura.sql` (18 tablas) y `bd/02_SICA_QR_datos_prueba.sql` (datos ficticios:
   140 estudiantes, cinco por sección, con diez días de asistencia). Para volver a empezar desde
   cero, con la aplicación detenida, ejecutar `bd/00_SICA_QR_reiniciar.sql` (borra todo) y luego
   01 y 02.
2. **Contraseña.** Crear en la raíz del proyecto (junto a `pom.xml`) la carpeta `config` y,
   dentro, un archivo `application.properties` con una sola línea:
   `spring.datasource.password=TU_CONTRASENA`.
   Spring Boot lo lee automáticamente. Git ignora la carpeta `config/`, así la
   contraseña real nunca se sube a GitHub. Las fotos de los estudiantes se guardan en la
   carpeta `fotos/` y los documentos de las justificaciones en `justificaciones/`; ninguna
   de las dos se sube.
3. **Ejecutar.** Abrir `SicaQrApplication.java` y hacer clic en **Run**. Esperar el mensaje
   `Started SicaQrApplication`.
4. **Usar.** Abrir `http://localhost:8080` e iniciar sesión con un usuario de prueba.
5. **Probar la API.** Abrir `pruebas-api.http` (extensión *REST Client*) y enviar las peticiones en orden.

### Empaquetar con Maven y desplegar

El proyecto trae el **Maven Wrapper** (`mvnw` / `mvnw.cmd`): descarga Maven la primera vez.

```
.\mvnw.cmd clean package                  (compila, prueba y genera el JAR)
java -jar target\sica-qr-1.0.0.jar        (ejecuta el sistema sin VS Code)
```

Para publicarlo en la nube (Render, con `Dockerfile`), seguir [DESPLIEGUE.md](DESPLIEGUE.md).

### Usuarios de prueba

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin123` | Administrador |
| `auxiliar` | `auxiliar123` | Auxiliar de educación |
| `docente` | `docente123` | Tutor de Primaria 5.° A y docente de 6.° A |
| `docente2` | `docente123` | Tutora de Secundaria 3.° B y docente de 5.° B |
| `direccion` | `direccion123` | Dirección |

> Estas claves son solo de la **base local de prueba** (datos ficticios de `bd/02`). En la nube se
> reemplazan al cargar la base ([DESPLIEGUE.md](DESPLIEGUE.md), paso 2), así que no sirven en el
> sistema publicado. Hallazgo H-05 en [SEGURIDAD.md](SEGURIDAD.md).

### Avisos automáticos por WhatsApp (opcional)

Sin configurar nada, los avisos se envían a mano desde el celular del colegio. Para que
salgan solos se usa la **Cloud API de WhatsApp** de Meta, que es gratis con su número de prueba
(hasta 5 celulares registrados):

1. En <https://developers.facebook.com> crear una app de tipo **Business** y agregarle
   **WhatsApp**. En *API Setup* aparecen el número de prueba, el **Phone number ID** y un
   **token de acceso temporal**.
2. En *API Setup*, en el campo «To», agregar y verificar el celular que recibirá los avisos y
   enviarle el mensaje de prueba `hello_world`. Desde ese celular, **responder «hola»**: así
   Meta permite enviarle mensajes de texto durante 24 horas.
3. Ejecutar una vez `bd/03_SICA_QR_avisos_automaticos.sql` en la base `sica_qr` (permite el
   aviso del ingreso puntual).
4. Agregar en `config/application.properties`:

   ```properties
   sicaqr.whatsapp.token=EL_TOKEN_DE_META
   sicaqr.whatsapp.numero-id=EL_PHONE_NUMBER_ID
   # Demostración: todos los avisos van a este celular (los datos de los apoderados no cambian)
   sicaqr.whatsapp.numero-demo=9XXXXXXXX
   ```

5. Reiniciar la aplicación. En *Avisos por WhatsApp* aparece «Envío automático activo».

En la demostración solo salen solos los avisos de los ingresos que se registran (QR o DNI);
las inasistencias del cierre diario y las alertas quedan en la cola, para no llenar el celular
de prueba, y hasta el botón «Abrir WhatsApp» de la cola apunta al celular de prueba. En cualquier
modo, solo sale solo el aviso de la asistencia del día: las faltas de días pasados generadas con
el cierre manual quedan en la cola, donde se pueden enviar a mano o descartar. Para usarlo de verdad hace falta un número propio del colegio y una plantilla aprobada
por Meta (`sicaqr.whatsapp.plantilla=aviso_asistencia`, categoría *Utilidad*, idioma español),
con este texto: «Aviso de asistencia de la I.E. N.° 14762 Luciano Castillo Colonna: {{1}}
Mensaje enviado automáticamente por SICA-QR.»

> El registro de ingreso solo funciona en días de clases. Un sábado, domingo o feriado
> el sistema responde que no es día de clases, porque así lo indica el calendario escolar.

## 9. Pruebas de software

En VS Code: panel **Testing** → ejecutar todo. En la terminal, con el Maven Wrapper incluido
(no hace falta instalar Maven):

```
.\mvnw.cmd test        (Windows)
./mvnw test            (Linux / macOS)
```

Las pruebas de seguridad y su reporte están en [SEGURIDAD.md](SEGURIDAD.md).

| Tipo | Prueba | Verifica |
|---|---|---|
| Unitaria | `ClasificadorAsistenciaTest` | 07:35 puntual, 07:40 puntual, 07:41 tardanza, 09:00 inasistencia, y que un QR leído a las 07:20 y sincronizado a las 09:30 quede **puntual** |
| Unitaria | `UtilClaveTest` | Contraseñas con BCrypt: sin texto plano, sal distinta por clave, acepta el hash de PostgreSQL (pgcrypto) y el formato anterior, rechaza más de 72 bytes |
| Unitaria | `CorreccionRelojTest` | La hora de un celular atrasado o adelantado se corrige; más de 10 minutos de diferencia queda para revisión |
| Parametrizada | `EvaluadorAlertasTest` | Tabla de decisión de los niveles de alerta por tardanzas e inasistencias (incluye días seguidos) |
| Parametrizada | `PoliticaClaveTest` | La clave temporal cumple la política; se rechazan claves cortas, solo letras o solo números |
| Unitaria | `AvisoYFotoTest` | Enlace de WhatsApp con el 51 y el mensaje codificado; solo un celular peruano válido arma el enlace; texto «justificada»; formato de la foto y del documento de sustento por sus bytes |
| Con dobles (Mockito) | `ServicioEnvioAutomaticoTest` | Envío automático: en modo manual no envía; marca el aviso como enviado; en la demostración todo va al celular de prueba; si Meta rechaza queda fallido con el motivo y sin conexión sigue pendiente |
| Con dobles (Mockito) | `ServicioCierreDiarioTest` | La inasistencia automática solo se crea a quien no tiene registro, respeta la hora de corte de cada nivel, no se duplica y no se genera en feriados ni fines de semana |
| Integración (MockMvc) | `PermisosPorRolTest` | Sin sesión 401; cada rol solo usa sus rutas (403 en las demás), con Spring Security activo |
| Seguridad (Mockito) | `SeguridadAccesoTest` | Bloqueo al 5.º intento, mismo mensaje para usuario inexistente o clave incorrecta, inyección SQL tratada como texto, cuenta desactivada, migración a BCrypt |
| Seguridad (MockMvc) | `SeguridadWebTest` | Sesión nueva al iniciar (fijación de sesión), la sesión deja de servir al cerrarla y cabeceras de seguridad presentes |
| Unitaria | `ReporteAsistenciaTest` | Totales y porcentaje del reporte; el PDF y el Excel se generan y son archivos válidos, también sin registros |
| Unitaria | `FiltroMonitoreoTest` | Cuenta las peticiones a la API (5xx y 4xx aparte), ignora los archivos estáticos, anota las peticiones lentas y calcula el percentil 95 |
| Con dobles (Mockito) | `ServicioMonitoreoTest` | Estado operativo con 15 KPI; alertas por errores y CPU; base de datos caída; historial de 24 h; errores del log; logs de prueba INFO y ERROR |
| Unitaria | `MedicionSistemaTest` | Lecturas de memoria, CPU, disco e hilos dentro de rangos válidos |
| Con dobles (Mockito) | `ServicioMantenimientoTest` | Anula los avisos con más de 7 días, actualiza las estadísticas, queda en la auditoría si es manual y mide las carpetas |

`PermisosPorRolTest` también cubre la verificación por DNI (solo el auxiliar) y el monitoreo
(administrador y dirección; las pruebas y el mantenimiento, solo el administrador). En GitHub, la
pestaña **Actions** ejecuta todas las pruebas en cada push (`.github/workflows/pruebas.yml`).

La prueba de carga (no modifica datos) se ejecuta con Java 21, sin compilar:

```
java scripts/PruebaCarga.java http://localhost:8080 admin admin123 300 10
```

## 10. Ramas

| Rama | Contenido |
|---|---|
| `main` | Versión integrada |
| `sistema-completo` | Versión final; Render la despliega automáticamente |
| `backend` | `modelo`, `repositorio`, `servicio`, `controlador`, base de datos y pruebas |
| `frontend` | Pantallas en `src/main/resources/static` (HTML, CSS y JavaScript) |
