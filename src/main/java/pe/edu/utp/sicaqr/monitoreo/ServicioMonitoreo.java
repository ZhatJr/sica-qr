package pe.edu.utp.sicaqr.monitoreo;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import pe.edu.utp.sicaqr.dto.EstadoMonitoreoDto;
import pe.edu.utp.sicaqr.dto.IndicadorDto;
import pe.edu.utp.sicaqr.dto.MuestraMonitoreoDto;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;
import pe.edu.utp.sicaqr.servicio.ClasificadorAsistencia;
import pe.edu.utp.sicaqr.servicio.ServicioNotificacion;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * Monitoreo del sistema (avance 90 %). Cada minuto toma una muestra (CPU, memoria, peticiones,
 * errores, base de datos) y guarda las de las últimas 24 horas en memoria. Con ellas y con los
 * datos del día calcula los indicadores (KPI) del panel de monitoreo.
 *
 * <p>Las metas de cada indicador están en las constantes META_*; el plan de monitoreo
 * (MONITOREO.md) explica cada una.</p>
 */
@Service
public class ServicioMonitoreo {

    private static final Logger log = LoggerFactory.getLogger(ServicioMonitoreo.class);

    static final int MUESTRAS_24_HORAS = 24 * 60;
    static final double META_RESPUESTA_MS = 1000;
    static final double META_PERCENTIL95_MS = 3000;
    static final double META_ERRORES_PCT = 1;
    static final double META_CPU_PCT = 80;
    static final double META_MEMORIA_PCT = 85;
    static final double META_BD_MS = 200;
    static final double META_DISPONIBILIDAD_PCT = 99;
    static final double META_DISCO_LIBRE_PCT = 10;

    private final FiltroMonitoreo filtro;
    private final ContadorSesiones sesiones;
    private final MedicionSistema sistema;
    private final MeterRegistry metricas;
    private final JdbcTemplate jdbc;
    private final RegistroAsistenciaRepositorio registroRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final NotificacionRepositorio notificacionRepositorio;
    private final String version;

    private final Deque<MuestraMonitoreoDto> historial = new ArrayDeque<>();
    private volatile double erroresLogAnterior;

    public ServicioMonitoreo(FiltroMonitoreo filtro, ContadorSesiones sesiones, MedicionSistema sistema,
                             MeterRegistry metricas, JdbcTemplate jdbc,
                             RegistroAsistenciaRepositorio registroRepositorio,
                             MatriculaRepositorio matriculaRepositorio,
                             PeriodoAcademicoRepositorio periodoRepositorio,
                             NotificacionRepositorio notificacionRepositorio,
                             @Value("${info.aplicacion.version:desarrollo}") String version) {
        this.filtro = filtro;
        this.sesiones = sesiones;
        this.sistema = sistema;
        this.metricas = metricas;
        this.jdbc = jdbc;
        this.registroRepositorio = registroRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.notificacionRepositorio = notificacionRepositorio;
        this.version = version;
    }

    // ------------------------------------------------------------------
    //  Muestra por minuto
    // ------------------------------------------------------------------

    /** Toma la muestra del último minuto; la llama {@link TareaMonitoreo}. */
    public MuestraMonitoreoDto tomarMuestra(LocalDateTime ahora) {
        FiltroMonitoreo.Ventana ventana = filtro.cerrarVentana();
        long latencia = latenciaBaseDatos();
        double cpu = sistema.cpuProceso();
        double memoria = sistema.memoriaPorcentaje();
        double erroresLog = contador("error");

        MuestraMonitoreoDto muestra;
        synchronized (historial) {
            long erroresLogMinuto = Math.round(Math.max(0, erroresLog - erroresLogAnterior));
            erroresLogAnterior = erroresLog;
            muestra = new MuestraMonitoreoDto(ahora, cpu, memoria, ventana.peticiones(), ventana.errores(),
                    MedicionSistema.redondear(ventana.tiempoMedioMs()), ventana.percentil95Ms(),
                    sesiones.activas(), latencia >= 0, latencia, erroresLogMinuto);
            historial.addLast(muestra);
            while (historial.size() > MUESTRAS_24_HORAS) {
                historial.removeFirst();
            }
        }

        // Alertas en el log: quedan en logs/errores.log y en la consola de la nube
        if (latencia < 0) {
            log.error("MONITOREO · La base de datos no responde");
        } else if (latencia > META_BD_MS) {
            log.warn("MONITOREO · La base de datos respondió lento: {} ms (meta ≤ {} ms)", latencia, (long) META_BD_MS);
        }
        if (cpu > META_CPU_PCT) {
            log.warn("MONITOREO · Uso de CPU alto: {} % (meta ≤ {} %)", cpu, (long) META_CPU_PCT);
        }
        if (memoria > META_MEMORIA_PCT) {
            log.warn("MONITOREO · Memoria alta: {} % de {} MB (meta ≤ {} %)", memoria, sistema.memoriaMaximaMb(),
                    (long) META_MEMORIA_PCT);
        }
        if (ventana.peticiones() > 0 && ventana.tiempoMedioMs() > META_RESPUESTA_MS) {
            log.warn("MONITOREO · Respuesta lenta: {} ms de media en el último minuto (meta ≤ {} ms)",
                    Math.round(ventana.tiempoMedioMs()), (long) META_RESPUESTA_MS);
        }
        if (ahora.getMinute() % 15 == 0) {
            log.info("MONITOREO · CPU {} % · memoria {} % · {} peticiones/min · {} ms de media · {} usuarios · BD {} ms",
                    cpu, memoria, ventana.peticiones(), Math.round(ventana.tiempoMedioMs()), sesiones.activas(), latencia);
        }
        return muestra;
    }

    // ------------------------------------------------------------------
    //  Panel de monitoreo
    // ------------------------------------------------------------------

    public EstadoMonitoreoDto estado(LocalDateTime ahora) {
        List<MuestraMonitoreoDto> muestras;
        synchronized (historial) {
            muestras = new ArrayList<>(historial);
        }
        List<MuestraMonitoreoDto> ultimaHora = muestras.subList(Math.max(0, muestras.size() - 60), muestras.size());
        MuestraMonitoreoDto ultima = muestras.isEmpty() ? null : muestras.get(muestras.size() - 1);

        long latencia = latenciaBaseDatos();
        boolean bdDisponible = latencia >= 0;
        List<IndicadorDto> kpi = new ArrayList<>();

        // ---------- Rendimiento ----------
        double tiempoMedio = ultima != null && ultima.peticiones() > 0 ? ultima.tiempoMedioMs() : filtro.tiempoMedioMs();
        kpi.add(indicador("KPI-01", "RENDIMIENTO", "Tiempo medio de respuesta de la API",
                ms(tiempoMedio), "≤ " + ms(META_RESPUESTA_MS), tiempoMedio <= META_RESPUESTA_MS));

        long percentil95 = ultimaHora.stream().mapToLong(MuestraMonitoreoDto::percentil95Ms).max().orElse(0);
        kpi.add(indicador("KPI-02", "RENDIMIENTO", "Percentil 95 del tiempo de respuesta (última hora)",
                ms(percentil95), "≤ " + ms(META_PERCENTIL95_MS), percentil95 <= META_PERCENTIL95_MS));

        long porMinuto = ultima == null ? 0 : ultima.peticiones();
        long maximoMinuto = muestras.stream().mapToLong(MuestraMonitoreoDto::peticiones).max().orElse(0);
        kpi.add(informativo("KPI-03", "RENDIMIENTO", "Transacciones por minuto (peticiones a la API)",
                porMinuto + " por min · máximo " + maximoMinuto));

        kpi.add(informativo("KPI-04", "RENDIMIENTO", "Usuarios concurrentes (sesiones activas)",
                sesiones.activas() + " · máximo " + sesiones.maximo()));

        long peticionesHora = ultimaHora.stream().mapToLong(MuestraMonitoreoDto::peticiones).sum();
        long erroresHora = ultimaHora.stream().mapToLong(MuestraMonitoreoDto::errores).sum();
        if (peticionesHora == 0) {
            peticionesHora = filtro.total();
            erroresHora = filtro.errores();
        }
        double tasaErrores = peticionesHora == 0 ? 0 : erroresHora * 100.0 / peticionesHora;
        kpi.add(indicador("KPI-05", "RENDIMIENTO", "Tasa de errores del servidor (5xx)",
                porcentaje(tasaErrores) + " · " + erroresHora + " de " + peticionesHora,
                "≤ " + porcentaje(META_ERRORES_PCT), tasaErrores <= META_ERRORES_PCT));

        // ---------- Salud ----------
        kpi.add(indicador("KPI-06", "SALUD", "Base de datos (tiempo de respuesta)",
                bdDisponible ? latencia + " ms" : "Sin respuesta", "≤ " + ms(META_BD_MS),
                bdDisponible && latencia <= META_BD_MS));

        double disponibilidad = muestras.isEmpty() ? (bdDisponible ? 100 : 0)
                : muestras.stream().filter(MuestraMonitoreoDto::bdDisponible).count() * 100.0 / muestras.size();
        kpi.add(indicador("KPI-07", "SALUD", "Disponibilidad (últimas 24 h)",
                porcentaje(disponibilidad), "≥ " + porcentaje(META_DISPONIBILIDAD_PCT),
                disponibilidad >= META_DISPONIBILIDAD_PCT));

        double cpu = sistema.cpuProceso();
        kpi.add(indicador("KPI-08", "SALUD", "Uso de CPU de SICA-QR",
                porcentaje(cpu) + " · " + sistema.procesadores() + " núcleos", "≤ " + porcentaje(META_CPU_PCT),
                cpu <= META_CPU_PCT));

        double memoria = sistema.memoriaPorcentaje();
        kpi.add(indicador("KPI-09", "SALUD", "Uso de memoria (Java)",
                porcentaje(memoria) + " · " + sistema.memoriaUsadaMb() + " de " + sistema.memoriaMaximaMb() + " MB",
                "≤ " + porcentaje(META_MEMORIA_PCT), memoria <= META_MEMORIA_PCT));

        double disco = sistema.discoLibrePorcentaje();
        kpi.add(indicador("KPI-10", "SALUD", "Espacio libre en disco",
                porcentaje(disco), "≥ " + porcentaje(META_DISCO_LIBRE_PCT), disco >= META_DISCO_LIBRE_PCT));

        long erroresLog = ultimaHora.stream().mapToLong(MuestraMonitoreoDto::erroresLog).sum()
                + Math.round(Math.max(0, contador("error") - erroresLogAnterior));
        kpi.add(indicador("KPI-11", "SALUD", "Errores en el log (última hora)",
                erroresLog + (erroresLog == 1 ? " error" : " errores"), "0 errores", erroresLog == 0));

        kpi.add(informativo("KPI-12", "SALUD", "Conexiones a la base de datos en uso",
                Math.round(medidor("hikaricp.connections.active")) + " de "
                        + Math.round(medidor("hikaricp.connections.max"))));

        // ---------- Servicio (uso del sistema en el colegio) ----------
        kpi.add(informativo("KPI-13", "SERVICIO", "Ingresos registrados hoy", ingresosDeHoy(ahora.toLocalDate())));
        kpi.add(avisosDeHoy(ahora.toLocalDate()));
        kpi.add(informativo("KPI-15", "SERVICIO", "Tiempo activo desde el último arranque",
                duracion(sistema.tiempoActivoSegundos()) + " · " + sistema.hilos() + " hilos"));

        String estadoGeneral = !bdDisponible ? "SIN_BASE_DE_DATOS"
                : kpi.stream().anyMatch(i -> "ALERTA".equals(i.estado())) ? "DEGRADADO" : "OPERATIVO";
        return new EstadoMonitoreoDto(ahora, estadoGeneral, version, sistema.tiempoActivoSegundos(), kpi, muestras);
    }

    // ------------------------------------------------------------------
    //  Pruebas del monitoreo: escribir un mensaje de prueba en el log
    // ------------------------------------------------------------------

    /** Escribe un mensaje de prueba en el log con el nivel pedido (INFO, WARN o ERROR). */
    public String generarLogPrueba(String nivel, String usuario) {
        String texto = "PRUEBA DE MONITOREO · mensaje de nivel {} generado por {}";
        switch (nivel == null ? "" : nivel.toUpperCase(Locale.ROOT)) {
            case "INFO" -> log.info(texto, "INFO", usuario);
            case "WARN" -> log.warn(texto, "WARN", usuario);
            case "ERROR" -> log.error(texto, "ERROR", usuario,
                    new IllegalStateException("Excepción simulada para la prueba de monitoreo"));
            default -> throw new ReglaNegocioException("Nivel de log no válido: use INFO, WARN o ERROR");
        }
        return "Se escribió un mensaje de nivel " + nivel.toUpperCase(Locale.ROOT)
                + " en el log (consola, logs/sicaqr.log y logs/sicaqr.json)";
    }

    // ------------------------------------------------------------------
    //  Mediciones auxiliares
    // ------------------------------------------------------------------

    /** Tiempo de respuesta de la base de datos en ms, o -1 si no responde. */
    long latenciaBaseDatos() {
        long inicio = System.nanoTime();
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return (System.nanoTime() - inicio) / 1_000_000;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** Mensajes escritos en el log desde el arranque con ese nivel (métrica logback.events de Actuator). */
    private double contador(String nivel) {
        Counter c = metricas.find("logback.events").tag("level", nivel).counter();
        return c == null ? 0 : c.count();
    }

    private double medidor(String nombre) {
        Gauge g = metricas.find(nombre).gauge();
        return g == null ? 0 : g.value();
    }

    private String ingresosDeHoy(LocalDate hoy) {
        try {
            long ingresos = registroRepositorio.countByFechaAsistenciaAndEstado(hoy, ClasificadorAsistencia.PUNTUAL)
                    + registroRepositorio.countByFechaAsistenciaAndEstado(hoy, ClasificadorAsistencia.TARDANZA);
            long matriculados = periodoRepositorio.findByEstado("ACTIVO")
                    .map(p -> matriculaRepositorio.countByPeriodoAndEstado(p, "ACTIVA")).orElse(0L);
            return matriculados == 0 ? ingresos + " ingresos"
                    : ingresos + " de " + matriculados + " (" + porcentaje(ingresos * 100.0 / matriculados) + ")";
        } catch (RuntimeException e) {
            return "Sin datos";
        }
    }

    private IndicadorDto avisosDeHoy(LocalDate hoy) {
        try {
            LocalDateTime desde = hoy.atStartOfDay();
            long fallidos = notificacionRepositorio.countByEstadoAndCreadaEnGreaterThanEqual(ServicioNotificacion.FALLIDA, desde);
            long pendientes = notificacionRepositorio.countByEstadoAndCreadaEnGreaterThanEqual(ServicioNotificacion.PENDIENTE, desde);
            return indicador("KPI-14", "SERVICIO", "Avisos de WhatsApp fallidos hoy",
                    fallidos + " fallidos · " + pendientes + " por enviar", "0 fallidos", fallidos == 0);
        } catch (RuntimeException e) {
            return new IndicadorDto("KPI-14", "SERVICIO", "Avisos de WhatsApp fallidos hoy", "Sin datos", "0 fallidos", "ALERTA");
        }
    }

    private static IndicadorDto indicador(String codigo, String categoria, String nombre, String valor,
                                          String meta, boolean cumple) {
        return new IndicadorDto(codigo, categoria, nombre, valor, meta, cumple ? "OK" : "ALERTA");
    }

    private static IndicadorDto informativo(String codigo, String categoria, String nombre, String valor) {
        return new IndicadorDto(codigo, categoria, nombre, valor, "—", "INFO");
    }

    static String porcentaje(double valor) {
        return String.format(Locale.US, "%.1f %%", valor);
    }

    static String ms(double valor) {
        return Math.round(valor) + " ms";
    }

    static String duracion(long segundos) {
        long dias = segundos / 86_400;
        long horas = segundos % 86_400 / 3600;
        long minutos = segundos % 3600 / 60;
        return dias > 0 ? dias + " d " + horas + " h" : horas > 0 ? horas + " h " + minutos + " min" : minutos + " min";
    }
}
