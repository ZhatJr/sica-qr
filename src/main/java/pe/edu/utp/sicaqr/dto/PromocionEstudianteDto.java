package pe.edu.utp.sicaqr.dto;

/**
 * Estudiante de una sección del año que termina, para la promoción al año nuevo (V14).
 *
 * @param seccionNueva sección en la que ya está matriculado en el año nuevo, si la tiene
 */
public record PromocionEstudianteDto(Long idEstudiante, String codigo, String estudiante, String seccionNueva) {
}
