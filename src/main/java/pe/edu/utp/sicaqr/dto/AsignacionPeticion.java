package pe.edu.utp.sicaqr.dto;

/** Asigna una sección a un docente. El tipo es TUTOR o DOCENTE. */
public record AsignacionPeticion(Long idUsuario, Long idSeccion, String tipo) {
}
