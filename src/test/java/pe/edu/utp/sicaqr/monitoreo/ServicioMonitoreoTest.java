package pe.edu.utp.sicaqr.monitoreo;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import pe.edu.utp.sicaqr.dto.EstadoMonitoreoDto;
import pe.edu.utp.sicaqr.dto.IndicadorDto;
import pe.edu.utp.sicaqr.dto.MuestraMonitoreoDto;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Pruebas del monitoreo (avance 90 %): indicadores (KPI), alertas, historial y logs de prueba.
 * La base de datos y la lectura de CPU/memoria se reemplazan por dobles para fijar los valores.
 */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@MockitoSettings(strictness = Strictness.LENIENT)
class ServicioMonitoreoTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 3, 18, 31);

    @Mock private MedicionSistema sistema;
    @Mock private JdbcTemplate jdbc;
    @Mock private RegistroAsistenciaRepositorio registroRepositorio;
    @Mock private MatriculaRepositorio matriculaRepositorio;
    @Mock private PeriodoAcademicoRepositorio periodoRepositorio;
    @Mock private NotificacionRepositorio notificacionRepositorio;

    private FiltroMonitoreo filtro;
    private SimpleMeterRegistry metricas;
    private ServicioMonitoreo servicio;

    @BeforeEach
    void preparar() {
        filtro = new FiltroMonitoreo();
        metricas = new SimpleMeterRegistry();
        servicio = new ServicioMonitoreo(filtro, new ContadorSesiones(), sistema, metricas, jdbc,
                registroRepositorio, matriculaRepositorio, periodoRepositorio, notificacionRepositorio, "1.0.0");
        when(sistema.cpuProceso()).thenReturn(20.0);
        when(sistema.memoriaPorcentaje()).thenReturn(40.0);
        when(sistema.memoriaUsadaMb()).thenReturn(160L);
        when(sistema.memoriaMaximaMb()).thenReturn(400L);
        when(sistema.discoLibrePorcentaje()).thenReturn(60.0);
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
    }

    private void peticiones(int cantidad, int estado) throws Exception {
        FilterChain cadena = (req, res) -> ((HttpServletResponse) res).setStatus(estado);
        for (int i = 0; i < cantidad; i++) {
            filtro.doFilter(new MockHttpServletRequest("POST", "/api/asistencias/qr"), new MockHttpServletResponse(), cadena);
        }
    }

    private static IndicadorDto kpi(EstadoMonitoreoDto estado, String codigo) {
        return estado.indicadores().stream().filter(i -> i.codigo().equals(codigo)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Con todo dentro de la meta el sistema está OPERATIVO y hay al menos 10 indicadores")
    void operativo() throws Exception {
        peticiones(10, 200);
        servicio.tomarMuestra(AHORA);

        EstadoMonitoreoDto estado = servicio.estado(AHORA);

        assertEquals("OPERATIVO", estado.estadoGeneral());
        assertTrue(estado.indicadores().size() >= 10);
        assertEquals("10 por min · máximo 10", kpi(estado, "KPI-03").valor());
        assertEquals("OK", kpi(estado, "KPI-05").estado());
        assertEquals("100.0 %", kpi(estado, "KPI-07").valor());
    }

    @Test
    @DisplayName("Errores del servidor sobre la meta y CPU alta: alertas en el panel y en el log")
    void alertas(CapturedOutput salida) throws Exception {
        peticiones(8, 200);
        peticiones(2, 500);
        when(sistema.cpuProceso()).thenReturn(95.0);

        servicio.tomarMuestra(AHORA);
        EstadoMonitoreoDto estado = servicio.estado(AHORA);

        assertEquals("DEGRADADO", estado.estadoGeneral());
        assertEquals("ALERTA", kpi(estado, "KPI-05").estado());
        assertEquals("20.0 % · 2 de 10", kpi(estado, "KPI-05").valor());
        assertEquals("ALERTA", kpi(estado, "KPI-08").estado());
        assertTrue(salida.getOut().contains("Uso de CPU alto: 95.0 %"));
    }

    @Test
    @DisplayName("Si la base de datos no responde, el estado es SIN_BASE_DE_DATOS y se anota un ERROR")
    void baseDeDatosCaida(CapturedOutput salida) {
        when(jdbc.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("Connection refused"));

        MuestraMonitoreoDto muestra = servicio.tomarMuestra(AHORA);
        EstadoMonitoreoDto estado = servicio.estado(AHORA);

        assertFalse(muestra.bdDisponible());
        assertEquals("SIN_BASE_DE_DATOS", estado.estadoGeneral());
        assertEquals("Sin respuesta", kpi(estado, "KPI-06").valor());
        assertEquals("0.0 %", kpi(estado, "KPI-07").valor());
        assertTrue(salida.getOut().contains("La base de datos no responde"));
    }

    @Test
    @DisplayName("El historial guarda solo las últimas 24 horas (1440 muestras)")
    void historial24Horas() {
        for (int i = 0; i < 1500; i++) {
            servicio.tomarMuestra(AHORA.plusMinutes(i));
        }
        assertEquals(1440, servicio.estado(AHORA).historial().size());
    }

    @Test
    @DisplayName("Los errores escritos en el log aparecen en el indicador KPI-11")
    void erroresEnElLog() {
        metricas.counter("logback.events", "level", "error").increment(2);

        IndicadorDto errores = kpi(servicio.estado(AHORA), "KPI-11");

        assertEquals("ALERTA", errores.estado());
        assertTrue(errores.valor().startsWith("2 errores"));
    }

    @Test
    @DisplayName("Generar log INFO y ERROR: el mensaje de prueba queda en el log con su nivel")
    void logDePrueba(CapturedOutput salida) {
        servicio.generarLogPrueba("INFO", "admin");
        servicio.generarLogPrueba("ERROR", "admin");

        assertTrue(salida.getOut().contains("PRUEBA DE MONITOREO · mensaje de nivel INFO generado por admin"));
        assertTrue(salida.getOut().contains("PRUEBA DE MONITOREO · mensaje de nivel ERROR generado por admin"));
        assertTrue(salida.getOut().contains("Excepción simulada para la prueba de monitoreo"));
        assertThrows(ReglaNegocioException.class, () -> servicio.generarLogPrueba("TRACE", "admin"));
    }
}
