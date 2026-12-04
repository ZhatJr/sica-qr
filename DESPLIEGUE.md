# SICA-QR · Despliegue en la nube (Render)

```
Navegador / celular ──HTTPS──▶ Render: servicio web (Docker: Java 21 + Spring Boot)
                                          │  red interna
                                          ▼
                               Render Postgres (misma región)
```

**Se necesita:** el repositorio en GitHub, una cuenta en <https://render.com> (entrar con GitHub) y pgAdmin.

**Archivos del proyecto que usa el despliegue:**

| Archivo | Para qué sirve |
|---|---|
| `Dockerfile` | Compila con Maven (`mvn package`) y ejecuta el JAR con Java 21, en hora de Perú |
| `.dockerignore` | Deja fuera de la imagen los compilados, las fotos locales y `config/` (contraseñas) |
| `mvnw`, `mvnw.cmd`, `.mvn/` | Maven Wrapper: compilar sin instalar Maven |
| `src/main/resources/application.properties` | Lee el puerto, la base de datos y las claves desde variables de entorno |

## 1. Crear la base de datos

1. En Render: **New → Postgres**.
2. **Name:** `sica-qr-bd` · **Database:** `sica_qr` · **User:** `sicaqr`.
3. **Region:** la más cercana a Perú (Virginia u Ohio, en el este de EE. UU.). El servicio web debe ir en la misma.
4. **Plan:** Free → **Create database**.

La base gratuita vence a los 30 días (con 14 días de gracia): conviene crearla cerca de la fecha de presentación.

## 2. Cargar las tablas, los datos y cambiar las contraseñas

1. En la página de la base, **Connect → External**: copiar la URL. Tiene esta forma:
   `postgresql://USUARIO:CLAVE@HOST/BASE`
2. En pgAdmin: **Register → Server**.
   - *General* → Name: `SICA-QR nube`.
   - *Connection* → Host: `HOST` · Port: `5432` · Maintenance database: `BASE` · Username: `USUARIO` · Password: `CLAVE`.
   - *Parameters* → SSL mode: `require` → **Save**.
3. **Query Tool** sobre esa base: ejecutar `bd/01_SICA_QR_estructura.sql` y luego `bd/02_SICA_QR_datos_prueba.sql`.
4. **Obligatorio:** las contraseñas de prueba están publicadas en el README. Cambiarlas por una clave temporal
   que solo conozca el grupo; cada cuenta la deberá cambiar al entrar:

   ```sql
   UPDATE usuario
   SET clave_hash = crypt('ClaveTemporal2026', gen_salt('bf', 10)),
       debe_cambiar_clave = TRUE;
   ```

## 3. Crear el servicio web

1. **New → Web Service** → conectar GitHub → elegir el repositorio `sica-qr`.
2. **Name:** `sica-qr` (la dirección será `https://sica-qr.onrender.com` si está libre).
3. **Branch:** `sistema-completo` · **Language:** `Docker` · **Region:** la misma de la base · **Instance Type:** Free.
4. **Environment Variables** (los datos salen de **Connect → Internal** de la base):

   | Variable | Valor |
   |---|---|
   | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST_INTERNO:5432/BASE?stringtype=unspecified` |
   | `SPRING_DATASOURCE_USERNAME` | `USUARIO` |
   | `SPRING_DATASOURCE_PASSWORD` | `CLAVE` |
   | `COOKIE_SEGURA` | `true` |

   `HOST_INTERNO` es lo que va después de `@` en la URL interna (por ejemplo, `dpg-xxxxxxxx-a`).
5. **Advanced → Health Check Path:** `/actuator/health` (responde `{"status":"UP"}` cuando la aplicación
   y la base de datos funcionan; Render no da por terminado un despliegue hasta que responde).
6. **Create Web Service**. La primera construcción tarda varios minutos. En **Logs** debe aparecer
   `Started SicaQrApplication`.

   Si el arranque se queda detenido (pasan varios minutos sin líneas nuevas después de
   `Exposing ... endpoints beneath base path '/actuator'`), la instancia gratuita se quedó corta de
   memoria o de CPU: agregar la variable `JAVA_TOOL_OPTIONS` con el valor
   `-Xmx256m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1` y elegir **Save and deploy**.

Cada `git push` a la rama vuelve a desplegar el sistema solo (*Auto-Deploy*).

## 4. Verificar (evidencias para el 80 %)

- Abrir `https://sica-qr.onrender.com`: candado de HTTPS y pantalla de inicio de sesión.
- Abrir `https://sica-qr.onrender.com/actuator/health`: `{"status":"UP"}`.
- Entrar con la clave temporal y cambiarla.
- Como administrador, abrir **Monitoreo**: estado *Operativo* y los indicadores medidos en la nube.
- Capturas sugeridas: panel de Render con el despliegue en vivo, **Logs** con `Started SicaQrApplication`,
  el navegador con el candado, pgAdmin con las tablas en la nube y `.\mvnw.cmd clean package` en la consola.

## 5. Pruebas de escaneo desde celulares

La cámara del navegador solo funciona con HTTPS, por eso estas pruebas se hacen con el sistema en la nube.

1. **Credenciales.** Como administrador: *Credenciales QR* → emitir las de algunos estudiantes →
   *Imprimir credenciales*. Sirve el papel impreso o el QR abierto en la pantalla de otra computadora.
2. **Horario.** La clasificación usa la hora de Perú y el horario del nivel (*Horario y calendario*).
   Para probar fuera del horario real, poner temporalmente la hora de entrada unos minutos después de
   la hora actual (puntual), o antes (tardanza). Sábados, domingos y feriados el sistema responde
   que no es día de clases.
3. **Celular del auxiliar.** Abrir la dirección en Chrome (Android) o Safari (iPhone), iniciar sesión
   como auxiliar → *Registro de ingreso* → *Activar cámara* → permitir la cámara.
4. **Escanear.** Debe aparecer la foto, el nombre y el estado (puntual o tardanza) con sonido y vibración.
   Un segundo escaneo del mismo estudiante avisa que ya registró su ingreso.
5. **Por DNI.** Pestaña *Buscar por DNI* → escribir el DNI → comprobar la foto → *Confirmar ingreso*.
6. **Sin conexión.** Activar el modo avión, escanear (queda en la cola del celular), quitar el modo avión:
   las lecturas se envían solas con su hora real.
7. **Instalar.** Menú del navegador → *Agregar a la pantalla de inicio* (PWA).
8. **Medir.** En *Monitoreo* (otra computadora, como administrador) se ven las transacciones por
   minuto y el tiempo de respuesta mientras se escanea.

Varias personas pueden escanear a la vez con su propio usuario auxiliar (crear más en *Usuarios*).

## 6. Avisos automáticos por WhatsApp (opcional)

Agregar en **Environment Variables**: `SICAQR_WHATSAPP_TOKEN`, `SICAQR_WHATSAPP_NUMEROID` y, para una
demostración, `SICAQR_WHATSAPP_NUMERODEMO`. Son los mismos valores de `config/application.properties`.

## 7. Monitoreo y respaldos en la nube

- **Logs:** pestaña *Logs* de Render (la consola del sistema). Los archivos `logs/*.log` del contenedor
  se borran al reiniciar.
- **Métricas:** *Monitoreo* en el sistema y, en Render, la pestaña *Metrics* (CPU y memoria del servicio).
- **Disponibilidad externa (opcional):** crear un monitor HTTP gratuito en <https://uptimerobot.com>
  contra `https://sica-qr.onrender.com/actuator/health` cada 5 minutos: avisa por correo si se cae y,
  de paso, evita que el servicio gratuito se duerma. También sirve `.\scripts\verificar-salud.ps1 -Url https://sica-qr.onrender.com -Programar`.
- **Respaldos:** la base gratuita no tiene copias; respaldarla desde la PC con la URL externa
  (ver [MANTENIMIENTO.md](MANTENIMIENTO.md), sección 4):
  `.\scripts\respaldo.ps1 -Conexion "postgresql://USUARIO:CLAVE@HOST/BASE?sslmode=require"`.

## Limitaciones del plan gratuito

- El servicio se **duerme tras 15 minutos sin visitas**; la siguiente visita tarda cerca de un minuto en
  responder. Mientras duerme no corren las tareas programadas (cierre del día y envío de avisos).
- El disco es **temporal**: las fotos y documentos subidos se borran al reiniciar o volver a desplegar.
- La base de datos gratuita vence a los 30 días y no tiene copias de seguridad.

Para uso real en el colegio haría falta un plan de pago (servicio sin suspensión, disco persistente y base
con respaldos).
