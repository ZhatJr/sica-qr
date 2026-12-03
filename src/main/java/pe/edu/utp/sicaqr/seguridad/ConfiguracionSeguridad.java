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

    private final ObjectMapper json;

    public ConfiguracionSeguridad(ObjectMapper json) {
        this.json = json;
    }

    @Bean
    public SecurityFilterChain cadenaDeSeguridad(HttpSecurity http) throws Exception {
        http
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
                        // V05: consulta de asistencia e historial por estudiante
                        .requestMatchers(HttpMethod.GET, "/api/asistencias", "/api/asistencias/**")
                                .hasAnyRole(Roles.ADMINISTRADOR, Roles.AUXILIAR, Roles.DOCENTE, Roles.DIRECCION)
                        // V05: reporte en Excel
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
