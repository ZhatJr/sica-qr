package pe.edu.utp.sicaqr.monitoreo;

import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

/**
 * Mide cada petición a la API (/api/**): tiempo de respuesta y resultado (2xx, 4xx, 5xx).
 * Va primero en la cadena de filtros, así también cuenta las peticiones que Spring Security rechaza.
 *
 * <p>Los datos se usan de dos formas: el panel de monitoreo los lee por minuto ({@link #cerrarVentana()})
 * y Micrometer los publica para Prometheus como {@code sicaqr_api_peticiones_seconds}.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class FiltroMonitoreo extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(FiltroMonitoreo.class);
    private static final int MAXIMO_POR_VENTANA = 20_000;

    /** Una petición que tarda más que esto se anota en el log como lenta (WARN). */
    private final long umbralLentaMs;

    // Totales desde el arranque
    private final LongAdder total = new LongAdder();
    private final LongAdder errores = new LongAdder();
    private final LongAdder rechazos = new LongAdder();
    private final LongAdder tiempoTotalMs = new LongAdder();

    // Peticiones del minuto en curso
    private final List<Long> duracionesVentana = new ArrayList<>();
    private long erroresVentana;
    private long rechazosVentana;

    public FiltroMonitoreo() {
        this(2000);
    }

    FiltroMonitoreo(long umbralLentaMs) {
        this.umbralLentaMs = umbralLentaMs;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain cadena)
            throws ServletException, IOException {
        long inicio = System.nanoTime();
        boolean fallo = false;
        try {
            cadena.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException e) {
            fallo = true;
            throw e;
        } finally {
            long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
            int estado = fallo ? 500 : response.getStatus();
            registrar(request.getMethod(), request.getRequestURI(), estado, ms);
        }
    }

    /** Anota una petición terminada. */
    void registrar(String metodo, String ruta, int estado, long ms) {
        total.increment();
        tiempoTotalMs.add(ms);
        String resultado = estado >= 500 ? "error" : estado >= 400 ? "rechazo" : "ok";
        if (estado >= 500) {
            errores.increment();
        } else if (estado >= 400) {
            rechazos.increment();
        }
        synchronized (duracionesVentana) {
            if (duracionesVentana.size() < MAXIMO_POR_VENTANA) {
                duracionesVentana.add(ms);
            }
            if (estado >= 500) {
                erroresVentana++;
            } else if (estado >= 400) {
                rechazosVentana++;
            }
        }
        Timer.builder("sicaqr.api.peticiones")
                .description("Tiempo de respuesta de la API de SICA-QR")
                .tag("metodo", metodo)
                .tag("resultado", resultado)
                .publishPercentiles(0.5, 0.95)
                .register(Metrics.globalRegistry)
                .record(ms, TimeUnit.MILLISECONDS);

        if (ms > umbralLentaMs) {
            log.warn("Petición lenta: {} {} tardó {} ms (respuesta {})", metodo, ruta, ms, estado);
        }
    }

    /**
     * Devuelve lo medido desde la última llamada y empieza una ventana nueva.
     * La tarea de monitoreo la llama una vez por minuto.
     */
    public Ventana cerrarVentana() {
        List<Long> duraciones;
        long erroresMinuto;
        long rechazosMinuto;
        synchronized (duracionesVentana) {
            duraciones = new ArrayList<>(duracionesVentana);
            erroresMinuto = erroresVentana;
            rechazosMinuto = rechazosVentana;
            duracionesVentana.clear();
            erroresVentana = 0;
            rechazosVentana = 0;
        }
        return Ventana.de(duraciones, erroresMinuto, rechazosMinuto);
    }

    public long total() {
        return total.sum();
    }

    public long errores() {
        return errores.sum();
    }

    public long rechazos() {
        return rechazos.sum();
    }

    /** Tiempo medio de respuesta desde el arranque, en milisegundos. */
    public double tiempoMedioMs() {
        long n = total.sum();
        return n == 0 ? 0 : (double) tiempoTotalMs.sum() / n;
    }

    /** Peticiones de un intervalo: cantidad, errores (5xx), rechazos (4xx), tiempo medio y percentil 95. */
    public record Ventana(long peticiones, long errores, long rechazos, double tiempoMedioMs, long percentil95Ms) {

        static Ventana de(List<Long> duraciones, long errores, long rechazos) {
            if (duraciones.isEmpty()) {
                return new Ventana(0, errores, rechazos, 0, 0);
            }
            List<Long> ordenadas = new ArrayList<>(duraciones);
            Collections.sort(ordenadas);
            double media = ordenadas.stream().mapToLong(Long::longValue).average().orElse(0);
            int posicion = (int) Math.ceil(0.95 * ordenadas.size()) - 1;
            return new Ventana(ordenadas.size(), errores, rechazos, media, ordenadas.get(Math.max(posicion, 0)));
        }
    }
}
