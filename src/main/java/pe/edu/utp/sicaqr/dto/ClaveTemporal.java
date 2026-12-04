package pe.edu.utp.sicaqr.dto;

/**
 * Contraseña temporal generada al crear una cuenta o restablecer su clave.
 * Se muestra una sola vez al administrador; el usuario debe cambiarla al ingresar.
 */
public record ClaveTemporal(Long idUsuario, String nombreUsuario, String clave) {
}
