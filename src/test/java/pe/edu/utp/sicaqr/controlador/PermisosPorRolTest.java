package pe.edu.utp.sicaqr.controlador;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.seguridad.ConfiguracionSeguridad;
import pe.edu.utp.sicaqr.servicio.ServicioAlertas;
import pe.edu.utp.sicaqr.servicio.ServicioAnioEscolar;
import pe.edu.utp.sicaqr.monitoreo.ServicioMantenimiento;
import pe.edu.utp.sicaqr.monitoreo.ServicioMonitoreo;
import pe.edu.utp.sicaqr.servicio.ServicioAsistencia;
import pe.edu.utp.sicaqr.servicio.ServicioCierreDiario;
import pe.edu.utp.sicaqr.servicio.ServicioEstudiantes;
import pe.edu.utp.sicaqr.servicio.ServicioInstitucional;
import pe.edu.utp.sicaqr.servicio.ServicioSeguimiento;
import pe.edu.utp.sicaqr.servicio.ServicioUsuarios;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integración de los permisos por rol (RF-12) con MockMvc.
 * Se levantan los controladores y Spring Security; los servicios se reemplazan por dobles,
 * así se verifica solo quién puede usar cada ruta.
 */
@WebMvcTest(controllers = {AdministracionControlador.class, AsistenciaControlador.class, SeguimientoControlador.class,
        MonitoreoControlador.class})
@Import(ConfiguracionSeguridad.class)
class PermisosPorRolTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean private ServicioUsuarios servicioUsuarios;
    @MockitoBean private ServicioEstudiantes servicioEstudiantes;
    @MockitoBean private ServicioInstitucional servicioInstitucional;
    @MockitoBean private ServicioAnioEscolar servicioAnioEscolar;
    @MockitoBean private ServicioAsistencia servicioAsistencia;
    @MockitoBean private ServicioCierreDiario servicioCierreDiario;
    @MockitoBean private ServicioAlertas servicioAlertas;
    @MockitoBean private ServicioSeguimiento servicioSeguimiento;
    @MockitoBean private ServicioMonitoreo servicioMonitoreo;
    @MockitoBean private ServicioMantenimiento servicioMantenimiento;

    /** Sesión iniciada con el rol indicado, igual que la que crea el inicio de sesión. */
    private static RequestPostProcessor sesion(String rol) {
        UsuarioSesion usuario = new UsuarioSesion(1L, rol.toLowerCase(), "Usuario de prueba", rol, false);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(
                usuario, null, List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }

    @Test
    @DisplayName("Sin sesión, la API responde 401 con el mensaje en JSON")
    void sinSesion() throws Exception {
        mvc.perform(get("/api/admin/usuarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Debe iniciar sesión"));
    }

    @Test
    @DisplayName("El administrador entra a la gestión de usuarios")
    void administradorGestionaUsuarios() throws Exception {
        mvc.perform(get("/api/admin/usuarios").with(sesion("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("El auxiliar y el docente no entran a la administración")
    void otrosRolesNoAdministran() throws Exception {
        mvc.perform(get("/api/admin/usuarios").with(sesion("AUXILIAR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Su rol no tiene permiso para esta operación"));
        mvc.perform(get("/api/admin/estudiantes").with(sesion("DOCENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Solo el administrador quita la foto de un estudiante")
    void eliminarFoto() throws Exception {
        mvc.perform(delete("/api/admin/estudiantes/4/foto").with(sesion("AUXILIAR")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/estudiantes/4/foto").with(sesion("ADMINISTRADOR")))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("La dirección consulta la auditoría, pero no cambia la configuración")
    void direccionSoloConsultaAuditoria() throws Exception {
        mvc.perform(get("/api/admin/auditoria").with(sesion("DIRECCION")))
                .andExpect(status().isOk());
        mvc.perform(put("/api/admin/configuracion").with(sesion("DIRECCION"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Monitoreo: lo consultan el administrador y la dirección; las pruebas y el mantenimiento, solo el administrador")
    void monitoreo() throws Exception {
        when(servicioMonitoreo.generarLogPrueba(anyString(), anyString())).thenReturn("Mensaje escrito en el log");
        mvc.perform(get("/api/admin/monitoreo").with(sesion("DIRECCION"))).andExpect(status().isOk());
        mvc.perform(get("/api/admin/monitoreo").with(sesion("ADMINISTRADOR"))).andExpect(status().isOk());
        mvc.perform(get("/api/admin/monitoreo").with(sesion("DOCENTE"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/monitoreo").with(sesion("AUXILIAR"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/monitoreo/prueba-log").param("nivel", "INFO").with(sesion("DIRECCION")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/monitoreo/prueba-log").param("nivel", "INFO").with(sesion("ADMINISTRADOR")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/admin/monitoreo/mantenimiento").with(sesion("DIRECCION")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Solo el auxiliar busca por DNI para confirmar con la foto (RF-10)")
    void verificacionPorDni() throws Exception {
        mvc.perform(get("/api/asistencias/dni/71234567").with(sesion("DOCENTE")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/asistencias/dni/71234567").with(sesion("DIRECCION")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/asistencias/dni/71234567").with(sesion("AUXILIAR")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Solo el auxiliar registra ingresos por QR")
    void soloElAuxiliarRegistraIngresos() throws Exception {
        String lectura = "{\"token\":\"x\"}";
        mvc.perform(post("/api/asistencias/qr").with(sesion("DOCENTE"))
                        .contentType(MediaType.APPLICATION_JSON).content(lectura))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/asistencias/qr").with(sesion("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(lectura))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Solo el administrador corrige un registro o cierra el día a mano")
    void correccionYCierreSoloAdministrador() throws Exception {
        mvc.perform(put("/api/asistencias/5").with(sesion("AUXILIAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"PUNTUAL\",\"motivo\":\"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/asistencias/cierre").with(sesion("DOCENTE")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/asistencias/cierre").with(sesion("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    /** Formulario de justificación con su documento de sustento, como lo envía la pantalla V07. */
    private static RequestBuilder justificacionDe(String rol) {
        MockMultipartFile documento = new MockMultipartFile("documento", "certificado.pdf",
                MediaType.APPLICATION_PDF_VALUE, "%PDF-1.7".getBytes());
        return multipart("/api/justificaciones").file(documento)
                .param("dni", "81234501").param("fecha", "2026-11-20").param("motivo", "Salud")
                .with(sesion(rol));
    }

    @Test
    @DisplayName("Registran justificaciones el auxiliar, la dirección y el administrador; el docente no (CU-05)")
    void registroDeJustificaciones() throws Exception {
        mvc.perform(justificacionDe("DOCENTE")).andExpect(status().isForbidden());
        for (String rol : List.of("AUXILIAR", "DIRECCION", "ADMINISTRADOR")) {
            mvc.perform(justificacionDe(rol)).andExpect(status().isCreated());
        }
        mvc.perform(get("/api/justificaciones").with(sesion("DOCENTE"))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("La lista «Por justificar» es de quien registra; el docente no la ve")
    void porJustificar() throws Exception {
        mvc.perform(get("/api/justificaciones/por-justificar").with(sesion("DOCENTE")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/justificaciones/por-justificar").with(sesion("AUXILIAR")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Aprueban o rechazan la dirección, el administrador o el tutor; el auxiliar no (CU-06)")
    void revisionDeJustificaciones() throws Exception {
        String aprobar = "{\"aprobar\":true}";
        mvc.perform(put("/api/justificaciones/3/revision").with(sesion("AUXILIAR"))
                        .contentType(MediaType.APPLICATION_JSON).content(aprobar))
                .andExpect(status().isForbidden());
        for (String rol : List.of("DIRECCION", "ADMINISTRADOR")) {
            mvc.perform(put("/api/justificaciones/3/revision").with(sesion(rol))
                            .contentType(MediaType.APPLICATION_JSON).content(aprobar))
                    .andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Las alertas son del docente y la dirección; los avisos, del administrador y el auxiliar")
    void alertasYAvisos() throws Exception {
        mvc.perform(get("/api/alertas").with(sesion("AUXILIAR"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/alertas").with(sesion("DOCENTE"))).andExpect(status().isOk());
        mvc.perform(get("/api/notificaciones").with(sesion("DOCENTE"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/notificaciones").with(sesion("AUXILIAR"))).andExpect(status().isOk());
        mvc.perform(get("/api/notificaciones/envio").with(sesion("DOCENTE"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Una ruta de la API que no está en la lista queda bloqueada")
    void rutaNoListada() throws Exception {
        mvc.perform(get("/api/otra-ruta").with(sesion("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
    }
}
