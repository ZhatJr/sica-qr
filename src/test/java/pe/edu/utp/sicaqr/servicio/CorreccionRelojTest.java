package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias de {@link CorreccionReloj}: hora real de una lectura hecha con un
 * celular cuyo reloj no coincide con el del servidor.
 */
class CorreccionRelojTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 11, 20, 8, 0);
    private static final int MAXIMO = 10;

    @Test
    @DisplayName("Reloj del celular en hora: la lectura no cambia")
    void relojEnHora() {
        LocalDateTime lectura = AHORA.minusMinutes(20);
        CorreccionReloj.Resultado r = CorreccionReloj.corregir(lectura, AHORA, AHORA, MAXIMO);
        assertEquals(lectura, r.capturadoEn());
        assertFalse(r.requiereRevision());
    }

    @Test
    @DisplayName("Celular 5 minutos atrasado: se suman 5 minutos a la lectura, sin revisión")
    void relojAtrasadoDentroDelMargen() {
        LocalDateTime lecturaCelular = LocalDateTime.of(2026, 11, 20, 7, 35);
        LocalDateTime envioCelular = AHORA.minusMinutes(5);
        CorreccionReloj.Resultado r = CorreccionReloj.corregir(lecturaCelular, envioCelular, AHORA, MAXIMO);
        assertEquals(LocalDateTime.of(2026, 11, 20, 7, 40), r.capturadoEn());
        assertFalse(r.requiereRevision());
    }

    @Test
    @DisplayName("Celular 30 minutos adelantado: se corrige y queda marcada para revisión")
    void relojAdelantadoFueraDelMargen() {
        LocalDateTime lecturaCelular = LocalDateTime.of(2026, 11, 20, 8, 5);
        LocalDateTime envioCelular = AHORA.plusMinutes(30);
        CorreccionReloj.Resultado r = CorreccionReloj.corregir(lecturaCelular, envioCelular, AHORA, MAXIMO);
        assertEquals(LocalDateTime.of(2026, 11, 20, 7, 35), r.capturadoEn());
        assertTrue(r.requiereRevision());
    }

    @Test
    @DisplayName("Lectura de la cola sin conexión enviada una hora después: conserva su hora")
    void lecturaEnColaConservaSuHora() {
        LocalDateTime lectura = LocalDateTime.of(2026, 11, 20, 7, 38);
        LocalDateTime envio = AHORA;   // el celular recuperó la conexión a las 08:00
        CorreccionReloj.Resultado r = CorreccionReloj.corregir(lectura, envio, AHORA, MAXIMO);
        assertEquals(lectura, r.capturadoEn());
        assertFalse(r.requiereRevision());
    }

    @Test
    @DisplayName("Sin hora de envío y lectura en el futuro: se usa la hora del servidor y se revisa")
    void sinHoraDeEnvioYLecturaFutura() {
        CorreccionReloj.Resultado r = CorreccionReloj.corregir(AHORA.plusMinutes(40), null, AHORA, MAXIMO);
        assertEquals(AHORA, r.capturadoEn());
        assertTrue(r.requiereRevision());
    }

    @Test
    @DisplayName("Sin hora de lectura: se usa la hora del servidor")
    void sinHoraDeLectura() {
        CorreccionReloj.Resultado r = CorreccionReloj.corregir(null, null, AHORA, MAXIMO);
        assertEquals(AHORA, r.capturadoEn());
        assertFalse(r.requiereRevision());
    }
}
