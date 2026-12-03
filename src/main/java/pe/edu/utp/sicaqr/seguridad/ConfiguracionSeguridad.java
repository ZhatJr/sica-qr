package pe.edu.utp.sicaqr.seguridad;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import pe.edu.utp.sicaqr.dto.MensajeError;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Configuración de Spring Security (RF-12).
 * Define qué rol puede usar cada ruta de la API, según el mapeo de ventanas
 * y usuarios (TABLA 25, ampliada con el módulo de administración). Spring Security
 * verifica el permiso antes de que la petición llegue al controlador; las rutas de la
 * API no listadas se rechazan.
 */
@Configuration
@EnableWebSecurity
public class ConfiguracionSeguridad {

    /**
     * Política de contenido (CSP): el navegador solo ejecuta scripts y carga recursos del
     * propio sitio, así un texto inyectado no puede correr código (defensa ante XSS).
     * Los estilos en línea se permiten porque algunas pantallas los usan en su HTML.
     */
    static final String POLITICA_CONTENIDO = "default-src 'self'; "
            + "script-src 'self'; "
            + "style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data: blob:; "
            + "media-src 'self' blob:; "
            + "worker-src 'self' blob:; "
            + "connect-src 'self'; "
            + "font-src 'self'; "
            + "manifest-src 'self'; "
            + "object-src 'none'; "
            + "base-uri 'self'; "
            + "form-action 'self'; "
            + "frame-ancestors 'none'";

    /** Funciones del navegador: solo la cámara (para escanear QR), y solo desde este sitio. */
    static final String POLITICA_PERMISOS = "camera=(self), microphone=(), geolocation=(), payment=(), usb=()";

    private final ObjectMapper json;

    public ConfiguracionSeguridad(ObjectMapper json) {
        this.json = json;
    }

    @Bean
    public SecurityFilterChain cadenaDeSeguridad(HttpSecurity http) throws Exception {
        http
                // Cabeceras de seguridad (S14). Spring ya agrega X-Content-Type-Options,
                // X-Frame-Options, Cache-Control y, con HTTPS, Strict-Transport-Security
                .headers(cabeceras -> cabeceras
                        .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_CONTENIDO))
                        .referrerPolicy(referer -> referer.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", POLITICA_PERMISOS)))

                // El inicio y cierre de sesión los maneja AutenticacionControlador
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                // API consumida solo por las pantallas del mismo sitio; la cookie
                // de sesión es SameSite=Strict (application.properties)
                .csrf(AbstractHttpConfigurer::disable)

                .authorizeHttpRequests(permisos -> permisos
                        // V01: inicio y cierre de sesión
                        .requestMatchers("/api/auth/login", "/api/auth/logout").permitAll()
                        // Sesión, cambio de contraseña, panel y secciones: cualquier usuario autenticado
                        .requestMatchers("/api/auth/sesion", "/api/auth/clave", "/api/panel/**", "/api/secciones")
                                .authenticated()
                        // V13: auditoría, también para la dirección
                        .requestMatchers(HttpMethod.GET, "/api/admin/auditoria")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.DIRECCION)
                        // V15: panel de monitoreo, también para la dirección (la prueba de logs, solo el administrador)
                        .requestMatchers(HttpMethod.GET, "/api/admin/monitoreo")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.DIRECCION)
                        // V09 a V12: administración
                        .requestMatchers("/api/admin/**").hasRole(Roles.ADMINISTRADOR)
                        // Foto del estudiante al escanear (V04) y en el carné (V03)
                        .requestMatchers(HttpMethod.GET, "/api/estudiantes/*/foto")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUXILIAR)
                        // V03: credenciales QR
                        .requestMatchers("/api/estudiantes", "/api/credenciales/**")
                                .hasRole(Roles.ADMINISTRADOR)
                        // V04: registro de ingreso
                        .requestMatchers(HttpMethod.POST, "/api/asistencias/qr", "/api/asistencias/dni")
                                .hasRole(Roles.AUXILIAR)
                        // Cierre manual del día y corrección de registros
                        .requestMatchers(HttpMethod.POST, "/api/asistencias/cierre").hasRole(Roles.ADMINISTRADOR)
                        .requestMatchers(HttpMethod.PUT, "/api/asistencias/*").hasRole(Roles.ADMINISTRADOR)
                        // V04: verificación del estudiante antes del registro por DNI (RF-10)
                        .requestMatchers(HttpMethod.GET, "/api/asistencias/dni/*").hasRole(Roles.AUXILIAR)
                        // V05: consulta de asistencia e historial por estudiante
                        .requestMatchers(HttpMethod.GET, "/api/asistencias", "/api/asistencias/**")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUXILIAR, Roles.DOCENTE, Roles.DIRECCION)
                        // V05: reporte en Excel o PDF
                        .requestMatchers("/api/reportes/**")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.DOCENTE, Roles.DIRECCION)
                        // V07: justificaciones (CU-05 y CU-06). Las registran el auxiliar, la dirección o el
                        // administrador; las del auxiliar las aprueban la dirección, el administrador o el tutor
                        .requestMatchers(HttpMethod.GET, "/api/justificaciones/por-justificar")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUXILIAR, Roles.DIRECCION)
                        .requestMatchers(HttpMethod.POST, "/api/justificaciones")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUXILIAR, Roles.DIRECCION)
                        .requestMatchers(HttpMethod.PUT, "/api/justificaciones/*/revision")
                                .hasAnyRole(Roles.DIRECCION, Roles.ADMINISTRADOR, Roles.DOCENTE)
                        .requestMatchers(HttpMethod.GET, "/api/justificaciones", "/api/justificaciones/*/documento")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUXILIAR, Roles.DOCENTE, Roles.DIRECCION)
                        // V08: alertas y su seguimiento
                        .requestMatchers("/api/alertas", "/api/alertas/**")
                                .hasAnyRole(Roles.DOCENTE, Roles.DIRECCION)
                        // V06: avisos por WhatsApp
                        .requestMatchers("/api/notificaciones", "/api/notificaciones/**")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUXILIAR)
                        // Cualquier otra ruta de la API queda bloqueada
                        .requestMatchers("/api/**").denyAll()
                        // Monitoreo con Spring Boot Actuator: el estado de salud es público (lo consulta la nube
                        // para saber si el sistema está vivo; el detalle solo lo ve el administrador). Las métricas
                        // para Prometheus: el administrador, o Prometheus instalado en la misma máquina
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/prometheus").access(new WebExpressionAuthorizationManager(
                                "hasRole('ADMINISTRADOR') or hasIpAddress('127.0.0.1') or hasIpAddress('::1')"))
                        .requestMatchers("/actuator/**").hasRole(Roles.ADMINISTRADOR)
                        // Pantallas, estilos y scripts: cada pantalla consulta la sesión al cargar
                        .anyRequest().permitAll())

                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint((request, response, e) ->
                                responder(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Debe iniciar sesión"))
                        .accessDeniedHandler((request, response, e) ->
                                responder(response, HttpServletResponse.SC_FORBIDDEN,
                                        "Su rol no tiene permiso para esta operación")));

        return http.build();
    }

    /** Respuesta de error con el mismo formato JSON que ManejadorErrores. */
    private void responder(HttpServletResponse response, int estado, String mensaje) throws IOException {
        response.setStatus(estado);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(response.getWriter(), new MensajeError(estado, mensaje));
    }
}
