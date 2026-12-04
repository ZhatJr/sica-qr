package pe.edu.utp.sicaqr.servicio;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.HeaderFooter;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import pe.edu.utp.sicaqr.dto.FilaAsistencia;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Reporte de asistencia en PDF con OpenPDF (RF-07).
 * Tiene los mismos totales, columnas y estados que el Excel ({@link ResumenReporte}).
 */
@Service
public class ServicioReportePdf implements ServicioReporte {

    private static final String[] COLUMNAS =
            {"Fecha", "Código", "Estudiante", "Sección", "Hora", "Estado", "Método", "Origen"};
    private static final float[] ANCHOS = {9, 9, 24, 13, 6, 18, 10, 11};

    private static final Color VERDE_MARCA = new Color(10, 108, 98);
    private static final Color PUNTUAL = new Color(220, 242, 228);
    private static final Color TARDANZA = new Color(255, 243, 205);
    private static final Color FALTA = new Color(250, 222, 222);

    private static final Font TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, Font.NORMAL, VERDE_MARCA);
    private static final Font NEGRITA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, Font.NORMAL);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, Font.NORMAL);
    private static final Font ENCABEZADO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Font.NORMAL, Color.WHITE);
    private static final Font PIE = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Font.NORMAL, Color.GRAY);

    @Override
    public byte[] generarReporteAsistencia(List<FilaAsistencia> filas, LocalDate desde, LocalDate hasta)
            throws IOException {

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4.rotate(), 28, 28, 28, 32);
        try {
            PdfWriter.getInstance(documento, salida);
            HeaderFooter pie = new HeaderFooter(new Phrase("SICA-QR · I.E. N.° 14762 · página ", PIE), true);
            pie.setBorder(Rectangle.NO_BORDER);
            pie.setAlignment(Element.ALIGN_RIGHT);
            documento.setFooter(pie);
            documento.open();

            // ---------- Cabecera ----------
            documento.add(new Paragraph("SICA-QR · Reporte de asistencia", TITULO));
            documento.add(new Paragraph("I.E. N.° 14762 \"Luciano Castillo Colonna\"", NEGRITA));
            Paragraph rango = new Paragraph("Del " + Formato.fecha(desde) + " al " + Formato.fecha(hasta)
                    + "   ·   Generado el " + Formato.fecha(LocalDate.now()) + " a las "
                    + Formato.hora(LocalDateTime.now()), NORMAL);
            rango.setSpacingAfter(8);
            documento.add(rango);

            // ---------- Totales (los mismos del Excel) ----------
            ResumenReporte resumen = ResumenReporte.de(filas);
            PdfPTable totales = new PdfPTable(7);
            totales.setWidthPercentage(100);
            totales.setSpacingAfter(10);
            totales.addCell(dato("Registros", String.valueOf(resumen.total())));
            totales.addCell(dato("Puntuales", String.valueOf(resumen.puntuales())));
            totales.addCell(dato("Tardanzas", String.valueOf(resumen.tardanzas())));
            totales.addCell(dato("Inasistencias", String.valueOf(resumen.inasistencias())));
            totales.addCell(dato("Justificadas", String.valueOf(resumen.justificadas())));
            totales.addCell(dato("Sin justificar", String.valueOf(resumen.injustificadas())));
            totales.addCell(dato("Asistencia", resumen.porcentajeTexto()));
            documento.add(totales);

            // ---------- Detalle ----------
            PdfPTable tabla = new PdfPTable(ANCHOS);
            tabla.setWidthPercentage(100);
            tabla.setHeaderRows(1);   // el encabezado se repite en cada página
            for (String columna : COLUMNAS) {
                PdfPCell celda = new PdfPCell(new Phrase(columna, ENCABEZADO));
                celda.setBackgroundColor(VERDE_MARCA);
                celda.setPadding(4);
                tabla.addCell(celda);
            }
            for (FilaAsistencia f : filas) {
                String[] valores = {Formato.fecha(f.fecha()), f.codigo(), f.estudiante(), f.seccion(),
                        f.hora(), Formato.estado(f.estado(), f.justificado(), f.ingresoTardio()),
                        f.metodo(), f.origen()};
                for (int i = 0; i < valores.length; i++) {
                    PdfPCell celda = new PdfPCell(new Phrase(valores[i] == null ? "" : valores[i], NORMAL));
                    celda.setPadding(3);
                    celda.setBorderColor(Color.LIGHT_GRAY);
                    if (i == 5) {
                        celda.setBackgroundColor(switch (f.estado()) {
                            case "PUNTUAL" -> PUNTUAL;
                            case "TARDANZA" -> TARDANZA;
                            default -> FALTA;
                        });
                    }
                    tabla.addCell(celda);
                }
            }
            documento.add(tabla);

            if (filas.isEmpty()) {
                documento.add(new Paragraph("No hay registros en el rango seleccionado.", NORMAL));
            }
        } catch (DocumentException e) {
            throw new IOException("No se pudo generar el PDF", e);
        } finally {
            if (documento.isOpen()) {
                documento.close();
            }
        }
        return salida.toByteArray();
    }

    /** Recuadro de un total: el nombre arriba y el número abajo. */
    private static PdfPCell dato(String nombre, String valor) {
        Paragraph contenido = new Paragraph(nombre + "\n", NORMAL);
        contenido.add(new Phrase(valor, NEGRITA));
        PdfPCell celda = new PdfPCell(contenido);
        celda.setPadding(5);
        celda.setBorderColor(Color.LIGHT_GRAY);
        celda.setHorizontalAlignment(Element.ALIGN_CENTER);
        return celda;
    }

    @Override
    public String getExtension() {
        return "pdf";
    }

    @Override
    public String getTipoContenido() {
        return "application/pdf";
    }
}
