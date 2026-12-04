package pe.edu.utp.sicaqr.dto;

import java.time.LocalTime;

/**
 * Horario y reglas de un nivel educativo; {@code nivelEducativo} null es la configuración
 * general que rige para los niveles sin horario propio (V12).
 */
public record ConfiguracionDto(
        Long idConfiguracion,
        String nivelEducativo,
        LocalTime horaEntrada,
        Integer toleranciaMinutos,
        LocalTime horaCorte,
        Integer plazoJustificacionDias,
        Integer umbralTardanzas,
        Integer umbralInasistencias,
        Integer desfaseRelojMinutos) {
}
