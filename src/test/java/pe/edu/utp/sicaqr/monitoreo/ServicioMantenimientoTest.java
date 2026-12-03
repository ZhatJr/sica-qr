package pe.edu.utp.sicaqr.monitoreo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;
import pe.edu.utp.sicaqr.dto.ResultadoMantenimientoDto;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;
import pe.edu.utp.sicaqr.servicio.ServicioAuditoria;
import pe.edu.utp.sicaqr.servicio.ServicioNotificacion;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas del mantenimiento preventivo (avance 100 %). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ServicioMantenimientoTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 4, 2, 30);

    @Mock private NotificacionRepositorio notificacionRepositorio;
    @Mock private JdbcTemplate jdbc;
    @Mock private ServicioAuditoria auditoria;

    private ServicioMantenimiento servicio(Path carpeta) {
        return new ServicioMantenimiento(notificacionRepositorio, jdbc, auditoria, 7,
                carpeta.resolve("fotos").toString(), carpeta.resolve("justificaciones").toString());
    }

    private static Notificacion aviso(String estado) {
        Notificacion n = new Notificacion();
        n.setEstado(estado);
        return n;
    }

    @Test
    @DisplayName("Anula los avisos pendientes o fallidos de hace más de 7 días y actualiza las estadísticas")
    void anulaAvisosAntiguos(@TempDir Path carpeta) {
        Notificacion pendiente = aviso(ServicioNotificacion.PENDIENTE);
        Notificacion fallida = aviso(ServicioNotificacion.FALLIDA);
        when(notificacionRepositorio.findByEstadoInAndCreadaEnBetween(any(), any(), eq(AHORA.minusDays(7))))
                .thenReturn(List.of(pendiente, fallida));
        when(jdbc.queryForObject(anyString(), eq(String.class))).thenReturn("12 MB");

        ResultadoMantenimientoDto r = servicio(carpeta).ejecutar(AHORA, null, null);

        assertEquals(2, r.avisosAnulados());
        assertEquals(ServicioNotificacion.ANULADA, pendiente.getEstado());
        assertEquals(ServicioNotificacion.ANULADA, fallida.getEstado());
        assertTrue(r.estadisticasActualizadas());
        assertEquals("12 MB", r.tamanoBaseDatos());
        assertEquals("AUTOMATICO", r.origen());
        verify(jdbc).execute("ANALYZE");
        verify(notificacionRepositorio).saveAll(List.of(pendiente, fallida));
        verify(auditoria, never()).registrar(any(), anyString(), anyString(), any(), anyMap(), any());
    }

    @Test
    @DisplayName("Si lo ejecuta el administrador queda en la auditoría como MANUAL")
    void manualQuedaEnAuditoria(@TempDir Path carpeta) {
        ResultadoMantenimientoDto r = servicio(carpeta).ejecutar(AHORA, 1L, "127.0.0.1");

        assertEquals("MANUAL", r.origen());
        verify(auditoria).registrar(eq(1L), eq("UPDATE"), eq("mantenimiento"), any(), anyMap(), eq("127.0.0.1"));
    }

    @Test
    @DisplayName("Mide la cantidad y el tamaño de los archivos de una carpeta")
    void mideCarpetas(@TempDir Path carpeta) throws Exception {
        Path fotos = Files.createDirectories(carpeta.resolve("fotos"));
        Files.write(fotos.resolve("1.jpg"), new byte[1000]);
        Files.write(fotos.resolve("2.jpg"), new byte[500]);

        assertArrayEquals(new long[]{2, 1500}, ServicioMantenimiento.medirCarpeta(fotos));
        assertArrayEquals(new long[]{0, 0}, ServicioMantenimiento.medirCarpeta(carpeta.resolve("no-existe")));
    }
}
