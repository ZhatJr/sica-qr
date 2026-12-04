package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/** Creación de un año escolar. */
public record PeriodoPeticion(Integer anio, LocalDate fechaInicio, LocalDate fechaFin) {
}
