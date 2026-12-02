package pe.edu.utp.sicaqr.controlador;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import pe.edu.utp.sicaqr.dto.CambioClavePeticion;
import pe.edu.utp.sicaqr.dto.LoginPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.seguridad.ControlAcceso;
import pe.edu.utp.sicaqr.servicio.ServicioAutenticacion;

/** API de inicio y cierre de sesión (V01, RF-12). */
@RestController
@RequestMapping("/api/auth")
public class AutenticacionControlador {

    private static final int MINUTOS_INACTIVIDAD = 30;   // RNF-04

    private final ServicioAutenticacion servicioAutenticacion;

    public AutenticacionControlador(ServicioAutenticacion servicioAutenticacion) {
        this.servicioAutenticacion = servicioAutenticacion;
    }

    /** POST /api/auth/login  { "usuario": "admin", "clave": "admin123" } */
    @PostMapping("/login")
    public UsuarioSesion iniciarSesion(@RequestBody LoginPeticion peticion, HttpServletRequest request) {

        UsuarioSesion usuario = servicioAutenticacion.iniciarSesion(
                peticion.usuario(), peticion.clave(), request.getRemoteAddr());

        // Nueva sesión tras autenticarse (prevención de fijación de sesión)
        HttpSession anterior = request.getSession(false);
        if (anterior != null) {
            anterior.invalidate();
        }
        HttpSession sesion = request.getSession(true);
        sesion.setMaxInactiveInterval(MINUTOS_INACTIVIDAD * 60);

        // Spring Security: el rol del usuario queda registrado en la sesión
        ControlAcceso.registrarAutenticacion(usuario, sesion);

        return usuario;
    }

    /** POST /api/auth/logout */
    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(HttpServletRequest request) {
        if (ControlAcceso.haySesion()) {
            servicioAutenticacion.cerrarSesion(ControlAcceso.usuarioActual(), request.getRemoteAddr());
        }
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    /** PUT /api/auth/clave  { "claveActual": "...", "claveNueva": "..." } */
    @PutMapping("/clave")
    public UsuarioSesion cambiarClave(@RequestBody CambioClavePeticion peticion, HttpServletRequest request) {
        UsuarioSesion actual = ControlAcceso.usuarioActual();
        UsuarioSesion actualizado = servicioAutenticacion.cambiarClave(actual.idUsuario(),
                peticion.claveActual(), peticion.claveNueva(), request.getRemoteAddr());
        // La sesión deja de exigir el cambio de contraseña
        ControlAcceso.registrarAutenticacion(actualizado, request.getSession(true));
        return actualizado;
    }

    /** GET /api/auth/sesion: usuario de la sesión actual. */
    @GetMapping("/sesion")
    public UsuarioSesion sesionActual() {
        return ControlAcceso.usuarioActual();
    }
}
