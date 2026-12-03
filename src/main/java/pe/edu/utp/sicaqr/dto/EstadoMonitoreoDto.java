package pe.edu.utp.sicaqr.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Respuesta del panel de monitoreo.
 *
 * @param estadoGeneral OPERATIVO, DEGRADADO (algún indicador fuera de meta) o SIN_BASE_DE_DATOS
 * @param historial     mediciones por minuto de las últimas 24 horas
 */
public record EstadoMonitoreoDto(
        LocalDateTime generadoEn,
        String estadoGeneral,
        String version,
        long tiempoActivoSegundos,
        List<IndicadorDto> indicadores,
        List<MuestraMonitoreoDto> historial) {
}
