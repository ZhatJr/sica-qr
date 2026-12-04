package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/**
 * Tardanza o inasistencia sin justificar que todavía está dentro del plazo (V07).
 * La lista la arma el sistema; no se crea ninguna justificación vacía.
 */
public record PorJustificarDto(
        Long idRegistro,
        String dni,
        String codigo,
        String estudiante,
        String seccion,
        LocalDate fecha,
        String estado,
        String hora,
        LocalDate plazoHasta) {
}
