package pe.edu.utp.sicaqr.monitoreo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Toma una muestra de monitoreo cada minuto (CPU, memoria, peticiones, base de datos)
 * y anota en el log el arranque del sistema.
 */
@Component
public class TareaMonitoreo {

    private static final Logger log = LoggerFactory.getLogger(TareaMonitoreo.class);

    private final ServicioMonitoreo servicioMonitoreo;
    private final MedicionSistema sistema;

    public TareaMonitoreo(ServicioMonitoreo servicioMonitoreo, MedicionSistema sistema) {
        this.servicioMonitoreo = servicioMonitoreo;
        this.sistema = sistema;
    }

    @Scheduled(initialDelay = 30_000, fixedRateString = "${sicaqr.monitoreo.intervalo-ms:60000}")
    public void tomarMuestra() {
        try {
            servicioMonitoreo.tomarMuestra(LocalDateTime.now());
        } catch (RuntimeException e) {
            log.error("No se pudo tomar la muestra de monitoreo", e);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        log.info("SICA-QR listo · {} núcleos · memoria máxima {} MB · disco libre {} %",
                sistema.procesadores(), sistema.memoriaMaximaMb(), sistema.discoLibrePorcentaje());
    }
}
