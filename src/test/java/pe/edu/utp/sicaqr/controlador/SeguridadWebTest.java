package pe.edu.utp.sicaqr.controlador;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.seguridad.ConfiguracionSeguridad;
import pe.edu.utp.sicaqr.servicio.ServicioAutenticacion;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de seguridad web (S14): sesiones y cabeceras de seguridad, con MockMvc y
 * Spring Security reales. El servicio de inicio de sesión se reemplaza por un doble.
 */
@WebMvcTest(controllers = AutenticacionControlador.class)
@Import(ConfiguracionSeguridad.class)
class SeguridadWebTest {

    private static final String LOGIN = "{\"usuario\":\"admin\",\"clave\":\"admin123\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean private ServicioAutenticacion servicioAutenticacion;

    private MockHttpSession iniciarSesion(MockHttpSession anterior) throws Exception {
        when(servicioAutenticacion.iniciarSesion(eq("admin"), eq("admin123"), any()))
                .thenReturn(new UsuarioSesion(1L, "admin", "Rosa Elena Purizaca Vite", "ADMINISTRADOR", false));
        var peticion = post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN);
        if (anterior != null) {
            peticion = peticion.session(anterior);
        }
        MvcResult resultado = mvc.perform(peticion).andExpect(status().isOk()).andReturn();
        MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);
        assertNotNull(sesion);
        return sesion;
    }

    @Test
    @DisplayName("Sin iniciar sesión, la sesión actual responde 401")
    void sinSesion() throws Exception {
        mvc.perform(get("/api/auth/sesion")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Al iniciar sesión se crea una sesión nueva: la anterior se invalida (fijación de sesión)")
    void sesionNuevaAlIniciar() throws Exception {
        MockHttpSession anterior = new MockHttpSession();
        MockHttpSession nueva = iniciarSesion(anterior);

        assertTrue(anterior.isInvalid());
        assertNotSame(anterior, nueva);
        mvc.perform(get("/api/auth/sesion").session(nueva)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Al cerrar sesión, la sesión deja de servir")
    void cierreDeSesion() throws Exception {
        MockHttpSession sesion = iniciarSesion(null);

        mvc.perform(post("/api/auth/logout").session(sesion)).andExpect(status().isNoContent());

        assertTrue(sesion.isInvalid());
        mvc.perform(get("/api/auth/sesion").session(sesion)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Las respuestas llevan las cabeceras de seguridad (CSP, anti-clickjacking, nosniff)")
    void cabecerasDeSeguridad() throws Exception {
        mvc.perform(get("/api/auth/sesion"))
                .andExpect(header().string("Content-Security-Policy",
                        containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy",
                        containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Permissions-Policy",
                        containsString("camera=(self)")));
    }
}
