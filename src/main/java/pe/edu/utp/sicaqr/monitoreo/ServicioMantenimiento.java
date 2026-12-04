package pe.edu.utp.sicaqr.monitoreo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import pe.edu.utp.sicaqr.dto.ResultadoMantenimientoDto;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;
import pe.edu.utp.sicaqr.servicio.ServicioAuditoria;
import pe.edu.utp.sicaqr.servicio.ServicioNotificacion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Mantenimiento preventivo del sistema (avance 100 %). Lo ejecuta {@link TareaMantenimiento} cada
 * madrugada, o el administrador desde la pantalla de Monitoreo:
 * <ol>
 *   <li>Anula los avisos de WhatsApp pendientes o fallidos con más de N días: ya no sirven al apoderado
 *       y solo ensucian la cola.</li>
 *   <li>Actualiza las estadísticas de PostgreSQL (ANALYZE) para que las consultas sigan siendo rápidas.</li>
 *   <li>Mide el tamaño de la base de datos y de las carpetas de fotos, documentos y logs, para planificar espacio.</li>
 * </ol>
 * Los respaldos de la base de datos se hacen con los scripts de la carpeta scripts/ (MANTENIMIENTO.md).
 */
@Service
public class ServicioMantenimiento {

    private static final Logger log = LoggerFactory.getLogger(ServicioMantenimiento.class);

    private final NotificacionRepositorio notificacionRepositorio;
    private final JdbcTemplate jdbc;
    private final ServicioAuditoria auditoria;
    private final int diasAvisos;
    private final Path carpetaFotos;
    private final Path carpetaJustificaciones;
    private final Path carpetaLogs = Path.of("logs");

    private volatile ResultadoMantenimientoDto ultimo;

    public ServicioMantenimiento(NotificacionRepositorio notificacionRepositorio, JdbcTemplate jdbc,
                                 ServicioAuditoria auditoria,
                                 @Value("${sicaqr.mantenimiento.dias-avisos:7}") int diasAvisos,
                                 @Value("${sicaqr.fotos.directorio:fotos}") String carpetaFotos,
                                 @Value("${sicaqr.justificaciones.directorio:justificaciones}") String carpetaJustificaciones) {
        this.notificacionRepositorio = notificacionRepositorio;
        this.jdbc = jdbc;
        this.auditoria = auditoria;
        this.diasAvisos = diasAvisos;
        this.carpetaFotos = Path.of(carpetaFotos);
        this.carpetaJustificaciones = Path.of(carpetaJustificaciones);
    }

    /**
     * Ejecuta el mantenimiento.
     *
     * @param idUsuario administrador que lo pidió, o {@code null} si es la tarea automática
     */
    public ResultadoMantenimientoDto ejecutar(LocalDateTime ahora, Long idUsuario, String ip) {
        long inicio = System.nanoTime();

        // 1. Avisos que ya no tiene sentido enviar
        List<Notificacion> antiguos = notificacionRepositorio.findByEstadoInAndCreadaEnBetween(
                List.of(ServicioNotificacion.PENDIENTE, ServicioNotificacion.FALLIDA),
                LocalDateTime.of(2000, 1, 1, 0, 0), ahora.minusDays(diasAvisos));
        antiguos.forEach(aviso -> {
            aviso.setEstado(ServicioNotificacion.ANULADA);
            aviso.setDetalleError("Anulado por el mantenimiento: más de " + diasAvisos + " días sin enviarse");
        });
        notificacionRepositorio.saveAll(antiguos);

        // 2. Estadísticas de PostgreSQL
        boolean analizado;
        try {
            jdbc.execute("ANALYZE");
            analizado = true;
        } catch (RuntimeException e) {
            log.warn("MANTENIMIENTO · No se pudieron actualizar las estadísticas de la base de datos: {}", e.getMessage());
            analizado = false;
        }

        // 3. Espacio usado
        String tamano;
        try {
            tamano = Objects.requireNonNullElse(jdbc.queryForObject(
                    "SELECT pg_size_pretty(pg_database_size(current_database()))", String.class), "Sin datos");
        } catch (RuntimeException e) {
            tamano = "Sin datos";
        }
        long[] fotos = medirCarpeta(carpetaFotos);
        long[] documentos = medirCarpeta(carpetaJustificaciones);
        long[] logs = medirCarpeta(carpetaLogs);

        ResultadoMantenimientoDto resultado = new ResultadoMantenimientoDto(ahora,
                idUsuario == null ? "AUTOMATICO" : "MANUAL", antiguos.size(), analizado, tamano,
                fotos[0], mb(fotos[1]), documentos[0], mb(documentos[1]), mb(logs[1]),
                (System.nanoTime() - inicio) / 1_000_000);
        ultimo = resultado;

        log.info("MANTENIMIENTO · {} avisos antiguos anulados · estadísticas {} · base de datos {} · fotos {} ({} MB) "
                        + "· documentos {} ({} MB) · logs {} MB · {} ms",
                resultado.avisosAnulados(), analizado ? "actualizadas" : "sin actualizar", tamano,
                resultado.archivosFotos(), resultado.mbFotos(), resultado.archivosJustificaciones(),
                resultado.mbJustificaciones(), resultado.mbLogs(), resultado.duracionMs());
        if (idUsuario != null) {
            auditoria.registrar(idUsuario, "UPDATE", "mantenimiento", null,
                    Map.of("avisos_anulados", resultado.avisosAnulados(), "estadisticas", analizado,
                            "base_de_datos", tamano), ip);
        }
        return resultado;
    }

    /** Resultado de la última ejecución desde que arrancó el sistema, o {@code null}. */
    public ResultadoMantenimientoDto ultimo() {
        return ultimo;
    }

    /** Cantidad de archivos y bytes de una carpeta (0 si no existe). */
    static long[] medirCarpeta(Path carpeta) {
        if (!Files.isDirectory(carpeta)) {
            return new long[]{0, 0};
        }
        try (Stream<Path> archivos = Files.walk(carpeta)) {
            long[] total = {0, 0};
            archivos.filter(Files::isRegularFile).forEach(a -> {
                total[0]++;
                try {
                    total[1] += Files.size(a);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
            return total;
        } catch (IOException | UncheckedIOException e) {
            return new long[]{0, 0};
        }
    }

    private static double mb(long bytes) {
        return Math.round(bytes / 1024.0 / 1024.0 * 10) / 10.0;
    }
}
