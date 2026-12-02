package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/** Asistencia de un día de clases para el gráfico de tendencia del panel (V02). */
public record PuntoTendencia(LocalDate fecha, long puntuales, long tardanzas, long inasistencias,
                             double porcentajeAsistencia) {
}
