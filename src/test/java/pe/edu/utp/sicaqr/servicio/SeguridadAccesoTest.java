package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.edu.utp.sicaqr.modelo.Rol;
import pe.edu.utp.sicaqr.modelo.Usuario;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de seguridad del inicio de sesión (S14: autenticación, contraseñas e inyección SQL).
 * La base de datos se reemplaza por un doble: se prueba la lógica del servicio.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SeguridadAccesoTest {

    private static final String IP = "127.0.0.1";

    @Mock private UsuarioRepositorio usuarioRepositorio;
    @Mock private ServicioAuditoria auditoria;

    private ServicioAutenticacionImpl servicio;
    private Usuario admin;

    @BeforeEach
    void preparar() {
        servicio = new ServicioAutenticacionImpl(usuarioRepositorio, auditoria);
        Rol rol = new Rol();
        rol.setNombre("ADMINISTRADOR");
        admin = new Usuario();
        admin.setIdUsuario(1L);
        admin.setRol(rol);
        admin.setNombreUsuario("admin");
        admin.setNombres("Rosa Elena");
        admin.setApellidos("Purizaca Vite");
        admin.setClaveHash(UtilClave.cifrar("admin123"));
        when(usuarioRepositorio.findByNombreUsuario(anyString())).thenReturn(Optional.empty());
        when(usuarioRepositorio.findByNombreUsuario("admin")).thenReturn(Optional.of(admin));
    }

    @Test
    @DisplayName("Al 5.º intento fallido la cuenta se bloquea, aunque luego se escriba la clave correcta")
    void bloqueoPorIntentos() {
        for (int intento = 1; intento <= 5; intento++) {
            assertThrows(ReglaNegocioException.class, () -> servicio.iniciarSesion("admin", "clave-mala1", IP));
        }
        assertEquals(5, admin.getIntentosFallidos());

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> servicio.iniciarSesion("admin", "admin123", IP));
        assertTrue(error.getMessage().contains("bloqueada"));
    }

    @Test
    @DisplayName("Usuario inexistente y contraseña incorrecta dan el mismo mensaje (no revela qué usuarios existen)")
    void mensajeGenerico() {
        String noExiste = assertThrows(ReglaNegocioException.class,
                () -> servicio.iniciarSesion("fantasma", "admin123", IP)).getMessage();
        String claveMala = assertThrows(ReglaNegocioException.class,
                () -> servicio.iniciarSesion("admin", "clave-mala1", IP)).getMessage();
        assertEquals(claveMala, noExiste);
    }

    @Test
    @DisplayName("Inyección SQL en el usuario y la clave: se tratan como texto y no dan acceso")
    void inyeccionSql() {
        String ataque = "admin' OR '1'='1' --";
        assertThrows(ReglaNegocioException.class, () -> servicio.iniciarSesion(ataque, "x' OR '1'='1", IP));
        // La consulta recibe el texto tal cual, como parámetro: no se arma SQL con él
        verify(usuarioRepositorio).findByNombreUsuario(ataque);

        assertThrows(ReglaNegocioException.class, () -> servicio.iniciarSesion("admin", "' OR '1'='1", IP));
        assertEquals(1, admin.getIntentosFallidos());
    }

    @Test
    @DisplayName("Una cuenta desactivada no puede iniciar sesión")
    void cuentaDesactivada() {
        admin.setActivo(false);
        assertThrows(ReglaNegocioException.class, () -> servicio.iniciarSesion("admin", "admin123", IP));
    }

    @Test
    @DisplayName("Una cuenta con el hash anterior (SHA-256) entra y su hash se reemplaza por BCrypt")
    void migracionABcrypt() {
        admin.setClaveHash("374ca1c6dcf652ef60b85fd5266c6a578c471362b27e8f2b978f73c786c1587d");

        servicio.iniciarSesion("admin", "admin123", IP);

        assertTrue(admin.getClaveHash().startsWith("$2"));
        assertTrue(UtilClave.coincide("admin123", admin.getClaveHash()));
        verify(usuarioRepositorio).save(admin);
    }
}
