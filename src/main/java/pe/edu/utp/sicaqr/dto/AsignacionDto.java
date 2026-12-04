package pe.edu.utp.sicaqr.dto;

/** Sección a cargo de un docente en el año activo (V11). */
public record AsignacionDto(Long idAsignacion, Long idUsuario, String docente, Long idSeccion, String seccion,
                            String tipo) {
}
