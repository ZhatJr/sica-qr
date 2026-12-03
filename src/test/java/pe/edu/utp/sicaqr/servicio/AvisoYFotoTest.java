package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas del enlace de WhatsApp de los avisos, del texto del estado en los reportes
 * y del reconocimiento del formato de la foto y del documento de sustento.
 */
class AvisoYFotoTest {

    @Test
    @DisplayName("Enlace de WhatsApp: agrega el 51 de Perú y codifica el mensaje")
    void enlaceWhatsApp() {
        String enlace = ServicioNotificacion.enlaceWhatsApp("951 234 567", "Llegó tarde: 07:52");
        assertTrue(enlace.startsWith("https://wa.me/51951234567?text="), enlace);
        assertTrue(enlace.endsWith("Lleg%C3%B3%20tarde%3A%2007%3A52"), enlace);
    }

    @Test
    @DisplayName("Enlace de WhatsApp: un número que ya trae el 51 no se duplica")
    void enlaceConCodigoDePais() {
        assertTrue(ServicioNotificacion.enlaceWhatsApp("+51 951234567", "x").startsWith("https://wa.me/51951234567?"));
    }

    @Test
    @DisplayName("Celular del apoderado: solo un celular peruano sirve para WhatsApp")
    void celularValido() {
        assertTrue(ServicioNotificacion.celularValido("951 234 567"));
        assertTrue(ServicioNotificacion.celularValido("+51 951234567"));
        assertFalse(ServicioNotificacion.celularValido("073 345678"));
        assertFalse(ServicioNotificacion.celularValido("gruiz@correo.pe"));
        assertFalse(ServicioNotificacion.celularValido(null));
    }

    @Test
    @DisplayName("Estado en el reporte: justificada y llegada después del corte")
    void textoDelEstado() {
        assertEquals("Puntual", Formato.estado("PUNTUAL", false, null));
        assertEquals("Tardanza justificada", Formato.estado("TARDANZA", true, null));
        assertEquals("Inasistencia (ingresó 09:20)", Formato.estado("INASISTENCIA", false, "09:20"));
    }

    @Test
    @DisplayName("Foto: se reconoce JPG y PNG por sus primeros bytes, no por el nombre")
    void formatoDeLaFoto() {
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0};
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};
        byte[] pdf = {'%', 'P', 'D', 'F', '-', '1', '.', '7', 0};
        assertEquals("jpg", ServicioEstudiantesImpl.extensionImagen(jpg));
        assertEquals("png", ServicioEstudiantesImpl.extensionImagen(png));
        assertNull(ServicioEstudiantesImpl.extensionImagen(pdf));
        assertNull(ServicioEstudiantesImpl.extensionImagen(new byte[0]));
    }

    @Test
    @DisplayName("Sustento de la justificación: se acepta PDF, JPG o PNG; otro archivo, no")
    void formatoDelDocumento() {
        byte[] pdf = {'%', 'P', 'D', 'F', '-', '1', '.', '7'};
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};
        byte[] texto = {'H', 'o', 'l', 'a', ' ', 'm', 'u', 'n', 'd', 'o'};
        assertEquals("pdf", ServicioSeguimientoImpl.extensionDocumento(pdf));
        assertEquals("png", ServicioSeguimientoImpl.extensionDocumento(png));
        assertNull(ServicioSeguimientoImpl.extensionDocumento(texto));
    }
}
