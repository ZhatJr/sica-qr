# SICA-QR · Pruebas de seguridad (avance 70 %)

Objetivo: verificar que el sistema protege los datos de los estudiantes (menores de edad, Ley N.° 29733)
y que cada usuario accede solo a lo que su rol permite, antes de publicarlo en la nube.

**Alcance:** inyección SQL, XSS, control de acceso, contraseñas y sesiones (lo que pide la entrega del 70 %),
más cabeceras de seguridad y transporte cifrado.

**Herramientas:** JUnit 5 y Mockito, MockMvc con Spring Security Test, OWASP ZAP y el navegador
(herramientas de desarrollador).

## 1. Casos de prueba

| ID | Vulnerabilidad | Prueba | Resultado esperado | Cómo se verifica | Estado |
|---|---|---|---|---|---|
| PS-01 | Inyección SQL | Iniciar sesión con usuario `admin' OR '1'='1' --` | Acceso denegado; el texto llega como parámetro, no como SQL | `SeguridadAccesoTest` · inyeccionSql | Cumple |
| PS-02 | Inyección SQL | Iniciar sesión como `admin` con clave `' OR '1'='1` | Acceso denegado y se cuenta el intento fallido | `SeguridadAccesoTest` · inyeccionSql | Cumple |
| PS-03 | XSS almacenado | Registrar un estudiante con nombres `<script>alert('XSS')</script>` y abrir Estudiantes, Consulta e Historial | Se ve el texto tal cual; no aparece ninguna alerta | Manual, con captura | Cumple (probado en pantalla; tomar la captura en el sistema) |
| PS-04 | XSS (defensa adicional) | Revisar la cabecera `Content-Security-Policy` | `script-src 'self'`: el navegador solo ejecuta scripts del propio sitio | `SeguridadWebTest` · cabecerasDeSeguridad | Cumple |
| PS-05 | Control de acceso | Pedir `/api/admin/usuarios` sin iniciar sesión | 401 «Debe iniciar sesión» | `PermisosPorRolTest` · sinSesion | Cumple |
| PS-06 | Control de acceso | Auxiliar y docente piden rutas de administración | 403 «Su rol no tiene permiso» | `PermisosPorRolTest` · otrosRolesNoAdministran | Cumple |
| PS-07 | Control de acceso | Pedir una ruta de la API que no existe en la lista | Bloqueada | `PermisosPorRolTest` · rutaNoListada | Cumple |
| PS-08 | Control de acceso | Escribir `http://localhost:8080/estudiantes.html` sin sesión, y como docente | Sin sesión vuelve al login sin mostrar datos; el docente vuelve al panel | Manual, con captura | Cumple |
| PS-09 | Contraseñas | Revisar la columna `clave_hash` de la tabla `usuario` | Ninguna clave en texto plano; hash BCrypt (`$2a$10$…`) distinto para cada usuario | `UtilClaveTest` y consulta en pgAdmin | Cumple (corregido, ver H-01) |
| PS-10 | Fuerza bruta | 5 intentos fallidos seguidos | La cuenta se bloquea, aunque luego se escriba la clave correcta | `SeguridadAccesoTest` · bloqueoPorIntentos | Cumple |
| PS-11 | Enumeración de usuarios | Usuario inexistente vs. clave incorrecta | El mismo mensaje en ambos casos | `SeguridadAccesoTest` · mensajeGenerico | Cumple |
| PS-12 | Política de contraseñas | Claves cortas, solo letras, solo números o de más de 64 caracteres | Rechazadas | `PoliticaClaveTest` | Cumple |
| PS-13 | Sesiones (fijación) | Iniciar sesión con una sesión previa | Se crea una sesión nueva y la anterior se invalida | `SeguridadWebTest` · sesionNuevaAlIniciar | Cumple |
| PS-14 | Sesiones (cierre) | Cerrar sesión y volver a usar la misma cookie | 401: la sesión ya no sirve | `SeguridadWebTest` · cierreDeSesion | Cumple |
| PS-15 | Sesiones (cookie) | Revisar la cookie `JSESSIONID` en el navegador (F12 → Application → Cookies) | `HttpOnly`, `SameSite=Strict`; en la nube también `Secure`; expira a los 30 min sin uso | Manual, con captura | Cumple |
| PS-16 | Clickjacking | Revisar `X-Frame-Options` y `frame-ancestors` | `DENY` y `'none'`: la página no se puede incrustar en otra | `SeguridadWebTest` · cabecerasDeSeguridad | Cumple |
| PS-17 | Escaneo de vulnerabilidades | OWASP ZAP, escaneo automático contra `http://localhost:8080` | Sin alertas de riesgo alto | Reporte HTML de ZAP (sección 3) | Por ejecutar |
| PS-18 | Transporte | Abrir el sistema publicado con `http://` | Redirige a `https://` (candado en el navegador) | Manual, en la nube | En el despliegue (80 %) |
| PS-19 | Exposición de métricas | Pedir `/actuator/prometheus`, `/actuator/metrics` y `/actuator/loggers` sin sesión desde otra computadora o celular | 401 «Debe iniciar sesión»; con un rol que no es administrador, 403 | Manual, con captura | Cumple |
| PS-20 | Exposición de información | Pedir `/actuator/health` sin sesión | Solo `{"status":"UP"}`, sin detalles de la base de datos ni del disco | Manual, con captura | Cumple |
| PS-21 | Control de acceso (monitoreo) | Docente o auxiliar piden `/api/admin/monitoreo`; la dirección pide la prueba de logs o el mantenimiento | 403 | `PermisosPorRolTest` · monitoreo | Cumple |

## 2. Hallazgos y observaciones levantadas

| ID | Hallazgo | Riesgo | Corrección | Estado |
|---|---|---|---|---|
| H-01 | Las contraseñas se guardaban con SHA-256 y la misma sal para todos: si roban la base, se pueden adivinar rápido | Medio | **BCrypt** con sal propia por contraseña (costo 10). Las cuentas antiguas se migran solas al iniciar sesión | Levantada |
| H-02 | Faltaban cabeceras `Content-Security-Policy`, `Referrer-Policy` y `Permissions-Policy` | Bajo / medio | Agregadas en `ConfiguracionSeguridad`; todas las pantallas probadas con la política activa | Levantada |
| H-03 | No había longitud máxima de contraseña (BCrypt solo usa los primeros 72 bytes) | Bajo | Máximo 64 caracteres | Levantada |
| H-04 | Sin HTTPS: en una red compartida se podría leer lo que se envía | Medio | HTTPS del proveedor en la nube, cookie `Secure` y `Strict-Transport-Security` | En el despliegue |
| H-05 | Las contraseñas de prueba (`admin123`…) están publicadas en el README | Alto si se publica tal cual | Cambiarlas al cargar la base en la nube ([DESPLIEGUE.md](DESPLIEGUE.md), paso 2) | Procedimiento definido |
| H-06 | La protección CSRF de Spring está desactivada | Bajo | Mitigado: la cookie de sesión es `SameSite=Strict` (no viaja desde otros sitios) y la API solo acepta JSON | Riesgo aceptado |
| H-07 | Al agregar Spring Boot Actuator (monitoreo), sus rutas podían mostrar métricas, configuración y niveles de log | Medio | Solo se publican `health`, `info`, `metrics`, `prometheus` y `loggers`; todas, salvo `health`, exigen el rol administrador (Prometheus, además, desde la misma máquina); `health` sin sesión no muestra detalles | Levantada |

## 3. Escaneo con OWASP ZAP

Solo se escanea el sistema propio (nunca un sitio ajeno sin autorización).

1. Descargar ZAP desde <https://www.zaproxy.org/download/> e instalarlo.
2. Iniciar SICA-QR (`Run` en VS Code) y comprobar que abre `http://localhost:8080`.
3. En ZAP: **Automated Scan** → *URL to attack*: `http://localhost:8080` → **Attack**.
4. Al terminar, revisar la pestaña **Alerts** (agrupadas por riesgo: High, Medium, Low, Informational).
5. **Report → Generate Report** → plantilla HTML → guardar el archivo como evidencia.
6. Cada alerta se anota en la tabla de hallazgos: si es real se corrige; si no aplica, se explica por qué.

## 4. Cómo ejecutar las pruebas automáticas

VS Code → panel **Testing** → ejecutar todo, o en la terminal `.\mvnw.cmd test`. Tomar captura del resultado
(todas en verde) como evidencia.
