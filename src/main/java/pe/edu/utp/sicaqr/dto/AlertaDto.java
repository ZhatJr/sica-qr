package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Alerta de acumulación y su seguimiento (V08, RF-08, RF-09). */
public record AlertaDto(
        Long idAlerta,
        String estudiante,
        String seccion,
        String tipo,
        String nivel,
        Integer cantidad,
        String estado,
        LocalDateTime generadaEn,
        LocalDate mes,
        String observacion,
        String atendidaPor,
        LocalDateTime atendidaEn) {
}
