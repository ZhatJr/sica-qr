package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/** Día del calendario escolar (V12). */
public record DiaCalendarioDto(LocalDate fecha, boolean esLaborable, String descripcion) {
}
