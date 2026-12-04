package pe.edu.utp.sicaqr.dto;

import java.time.LocalDateTime;

/** Cuenta de usuario en la pantalla de administración (V09). No incluye la contraseña. */
public record UsuarioDto(
        Long idUsuario,
        String nombreUsuario,
        String nombres,
        String apellidos,
        String correo,
        String rol,
        boolean activo,
        boolean bloqueado,
        boolean debeCambiarClave,
        LocalDateTime ultimoAcceso) {
}
