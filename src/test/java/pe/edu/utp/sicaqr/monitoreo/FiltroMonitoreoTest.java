package pe.edu.utp.sicaqr.monitoreo;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas del filtro que mide las peticiones a la API (monitoreo, avance 90 %). */
@ExtendWith(OutputCaptureExtension.class)
class FiltroMonitoreoTest {

    private static void peticion(FiltroMonitoreo filtro, String ruta, int estado) throws Exception {
        FilterChain cadena = (req, res) -> ((HttpServletResponse) res).setStatus(estado);
        filtro.doFilter(new MockHttpServletRequest("GET", ruta), new MockHttpServletResponse(), cadena);
    }

    @Test
    @DisplayName("Cuenta las peticiones a la API y separa errores del servidor (5xx) y rechazos (4xx)")
    void cuentaPeticiones() throws Exception {
        FiltroMonitoreo filtro = new FiltroMonitoreo();
        peticion(filtro, "/api/panel/resumen", 200);
        peticion(filtro, "/api/admin/usuarios", 403);
        peticion(filtro, "/api/asistencias/qr", 500);

        assertEquals(3, filtro.total());
        assertEquals(1, filtro.errores());
        assertEquals(1, filtro.rechazos());

        FiltroMonitoreo.Ventana minuto = filtro.cerrarVentana();
        assertEquals(3, minuto.peticiones());
        assertEquals(1, minuto.errores());
        assertEquals(0, filtro.cerrarVentana().peticiones(), "Cada minuto empieza una ventana nueva");
    }

    @Test
    @DisplayName("Las pantallas, estilos y scripts no se cuentan como transacciones")
    void ignoraArchivosEstaticos() throws Exception {
        FiltroMonitoreo filtro = new FiltroMonitoreo();
        peticion(filtro, "/css/estilos.css", 200);
        peticion(filtro, "/panel.html", 200);
        assertEquals(0, filtro.total());
    }

    @Test
    @DisplayName("Una petición más lenta que el umbral queda en el log como advertencia (WARN)")
    void peticionLenta(CapturedOutput salida) throws Exception {
        FiltroMonitoreo filtro = new FiltroMonitoreo(50);
        FilterChain lenta = (req, res) -> {
            try {
                Thread.sleep(80);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };
        filtro.doFilter(new MockHttpServletRequest("GET", "/api/asistencias"), new MockHttpServletResponse(), lenta);
        assertTrue(salida.getOut().contains("Petición lenta: GET /api/asistencias"));
    }

    @Test
    @DisplayName("Tiempo medio y percentil 95 de un minuto")
    void percentil95() {
        List<Long> duraciones = LongStream.rangeClosed(1, 100).boxed().toList();
        FiltroMonitoreo.Ventana v = FiltroMonitoreo.Ventana.de(duraciones, 0, 0);
        assertEquals(100, v.peticiones());
        assertEquals(50.5, v.tiempoMedioMs(), 0.001);
        assertEquals(95, v.percentil95Ms());
    }
}
