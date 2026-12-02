package pe.edu.utp.sicaqr.dto;

/** Alta o modificación de una cuenta. El rol es ADMINISTRADOR, AUXILIAR, DOCENTE o DIRECCION. */
public record UsuarioPeticion(String nombreUsuario, String nombres, String apellidos, String correo, String rol) {
}
