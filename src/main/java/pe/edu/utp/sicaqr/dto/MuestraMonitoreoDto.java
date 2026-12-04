package pe.edu.utp.sicaqr.dto;

import java.time.LocalDateTime;

/**
 * Medición tomada cada minuto por la tarea de monitoreo.
 *
 * @param peticiones     peticiones a la API en el minuto (transacciones por minuto)
 * @param errores        respuestas con error del servidor (5xx) en el minuto
 * @param tiempoMedioMs  tiempo medio de respuesta de la API en el minuto
 * @param percentil95Ms  el 95 % de las peticiones del minuto respondió en este tiempo o menos
 * @param bdDisponible   la base de datos respondió
 * @param erroresLog     mensajes de nivel ERROR escritos en el log durante el minuto
 */
public record MuestraMonitoreoDto(
        LocalDateTime momento,
        double cpu,
        double memoria,
        long peticiones,
        long errores,
        double tiempoMedioMs,
        long percentil95Ms,
        int sesiones,
        boolean bdDisponible,
        long latenciaBdMs,
        long erroresLog) {
}
