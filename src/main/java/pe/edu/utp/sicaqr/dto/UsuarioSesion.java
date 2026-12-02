package pe.edu.utp.sicaqr.dto;

import java.io.Serializable;

/**
 * Datos del usuario autenticado que se guardan en la sesión. No incluye la contraseña.
 *
 * @param debeCambiarClave la cuenta es nueva o su clave fue restablecida: debe cambiarla antes de continuar
 */
public record UsuarioSesion(Long idUsuario, String nombreUsuario, String nombreCompleto, String rol,
                            boolean debeCambiarClave)
        implements Serializable {
}
