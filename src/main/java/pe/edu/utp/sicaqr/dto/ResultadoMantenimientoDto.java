package pe.edu.utp.sicaqr.dto;

import java.time.LocalDateTime;

/**
 * Resultado de una ejecución del mantenimiento.
 *
 * @param origen                    AUTOMATICO (tarea nocturna) o MANUAL (botón del administrador)
 * @param avisosAnulados            avisos de WhatsApp pendientes o fallidos demasiado antiguos que se anularon
 * @param estadisticasActualizadas  se actualizaron las estadísticas de PostgreSQL (ANALYZE)
 * @param tamanoBaseDatos           tamaño de la base de datos, por ejemplo "12 MB"
 */
public record ResultadoMantenimientoDto(
        LocalDateTime ejecutadoEn,
        String origen,
        int avisosAnulados,
        boolean estadisticasActualizadas,
        String tamanoBaseDatos,
        long archivosFotos,
        double mbFotos,
        long archivosJustificaciones,
        double mbJustificaciones,
        double mbLogs,
        long duracionMs) {
}
