package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pe.edu.utp.sicaqr.dto.FilaAsistencia;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas del reporte de asistencia (RF-07): totales, Excel y PDF. */
class ReporteAsistenciaTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 1);

    private static FilaAsistencia fila(String estado, boolean justificado) {
        return new FilaAsistencia(1L, DIA, "EST-0001", "Quispe Chunga, María", "1.° A secundaria",
                "07:55", estado, "QR", "EN_LINEA", justificado, null, false);
    }

    private static final List<FilaAsistencia> FILAS = List.of(
            fila("PUNTUAL", false), fila("PUNTUAL", false), fila("PUNTUAL", false),
            fila("TARDANZA", true), fila("TARDANZA", false),
            fila("INASISTENCIA", false), fila("INASISTENCIA", true), fila("INASISTENCIA", false));

    @Test
    @DisplayName("Totales: puntuales, tardanzas, inasistencias, justificadas y % de asistencia")
    void totales() {
        ResumenReporte r = ResumenReporte.de(FILAS);
        assertEquals(8, r.total());
        assertEquals(3, r.puntuales());
        assertEquals(2, r.tardanzas());
        assertEquals(3, r.inasistencias());
        assertEquals(2, r.justificadas());
        assertEquals(3, r.injustificadas());
        assertEquals(62.5, r.porcentajeAsistencia(), 0.001);   // (3 + 2) / 8
        assertEquals("62.5 %", r.porcentajeTexto());
    }

    @Test
    @DisplayName("Sin registros el porcentaje es 0 (no divide entre cero)")
    void sinRegistros() {
        assertEquals(0.0, ResumenReporte.de(List.of()).porcentajeAsistencia(), 0.001);
    }

    @Test
    @DisplayName("El PDF se genera y es un documento PDF válido, también sin registros")
    void reportePdf() throws Exception {
        ServicioReportePdf pdf = new ServicioReportePdf();
        byte[] archivo = pdf.generarReporteAsistencia(FILAS, DIA, DIA);
        assertTrue(new String(archivo, 0, 5, StandardCharsets.ISO_8859_1).startsWith("%PDF-"));
        assertTrue(new String(archivo, StandardCharsets.ISO_8859_1).contains("%%EOF"));
        assertEquals("pdf", pdf.getExtension());
        assertEquals("application/pdf", pdf.getTipoContenido());

        byte[] vacio = pdf.generarReporteAsistencia(List.of(), DIA, DIA);
        assertTrue(new String(vacio, 0, 5, StandardCharsets.ISO_8859_1).startsWith("%PDF-"));
    }

    @Test
    @DisplayName("El Excel se genera (archivo .xlsx: comprimido ZIP que empieza con PK)")
    void reporteExcel() throws Exception {
        ServicioReporteExcel excel = new ServicioReporteExcel();
        byte[] archivo = excel.generarReporteAsistencia(FILAS, DIA, DIA);
        assertEquals('P', archivo[0]);
        assertEquals('K', archivo[1]);
        assertEquals("xlsx", excel.getExtension());
    }
}
