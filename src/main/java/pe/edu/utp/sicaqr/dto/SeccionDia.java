package pe.edu.utp.sicaqr.dto;

/** Asistencia de una sección en un día, para el gráfico por sección del panel (V02). */
public record SeccionDia(Long idSeccion, String seccion, long matriculados, long puntuales, long tardanzas,
                         long inasistencias, long sinRegistro, double porcentajeAsistencia) {
}
