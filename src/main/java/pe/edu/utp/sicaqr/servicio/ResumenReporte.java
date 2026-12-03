package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.FilaAsistencia;

import java.util.List;

/**
 * Totales del reporte de asistencia (RF-07). Los usan el Excel y el PDF, así los dos
 * formatos muestran exactamente los mismos números.
 *
 * @param porcentajeAsistencia ingresos (puntuales y tardanzas) sobre el total de registros
 */
public record ResumenReporte(long total, long puntuales, long tardanzas, long inasistencias,
                             long justificadas, long injustificadas, double porcentajeAsistencia) {

    public static ResumenReporte de(List<FilaAsistencia> filas) {
        long puntuales = filas.stream().filter(f -> ClasificadorAsistencia.PUNTUAL.equals(f.estado())).count();
        long tardanzas = filas.stream().filter(f -> ClasificadorAsistencia.TARDANZA.equals(f.estado())).count();
        long inasistencias = filas.stream().filter(f -> ClasificadorAsistencia.INASISTENCIA.equals(f.estado())).count();
        long justificadas = filas.stream()
                .filter(f -> !ClasificadorAsistencia.PUNTUAL.equals(f.estado()) && f.justificado()).count();
        long injustificadas = tardanzas + inasistencias - justificadas;
        double porcentaje = filas.isEmpty() ? 0 : Math.round((puntuales + tardanzas) * 1000.0 / filas.size()) / 10.0;
        return new ResumenReporte(filas.size(), puntuales, tardanzas, inasistencias,
                justificadas, injustificadas, porcentaje);
    }

    /** Ej.: «92.5 %» */
    public String porcentajeTexto() {
        return String.format(java.util.Locale.US, "%.1f %%", porcentajeAsistencia);
    }
}
