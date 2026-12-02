package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/** Año escolar (V14). El estado es PLANIFICADO, ACTIVO o CERRADO. */
public record PeriodoDto(Long idPeriodo, Integer anio, LocalDate fechaInicio, LocalDate fechaFin, String estado,
                         long matriculas) {
}
