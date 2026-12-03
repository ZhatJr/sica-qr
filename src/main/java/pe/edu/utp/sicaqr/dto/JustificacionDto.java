package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Justificación registrada (V07, RF-05). */
public record JustificacionDto(
        Long idJustificacion,
        String estudiante,
        String seccion,
        LocalDate fechaFalta,
        String estadoAsistencia,
        String motivo,
        String estado,
        LocalDateTime presentadaEn,
        String revisor,
        String observacion,
        String registradaPor,
        boolean tieneDocumento,
        LocalDateTime revisadaEn,
        String comentarioRevision) {
}
