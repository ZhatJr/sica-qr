package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/**
 * Fila de la consulta de asistencia (V05) y del reporte Excel.
 *
 * @param justificado   la tardanza o inasistencia tiene una justificación aprobada
 * @param ingresoTardio hora de llegada después del corte (la fila sigue como inasistencia)
 * @param revisionReloj la hora del celular difería de la del servidor más de lo permitido
 */
public record FilaAsistencia(
        Long idRegistro,
        LocalDate fecha,
        String codigo,
        String estudiante,
        String seccion,
        String hora,
        String estado,
        String metodo,
        String origen,
        boolean justificado,
        String ingresoTardio,
        boolean revisionReloj) {
}
