package pe.edu.utp.sicaqr.servicio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Tarea programada del envío automático de avisos (RF-09).
 * Cada 5 segundos revisa si hay avisos nuevos y los envía; así el apoderado recibe el
 * mensaje pocos segundos después de que se registra el ingreso. En modo manual no hace nada.
 */
@Component
public class TareaAvisosWhatsApp {

    private static final Logger log = LoggerFactory.getLogger(TareaAvisosWhatsApp.class);

    private final ServicioEnvioAutomatico servicioEnvio;
    private final ConfiguracionWhatsApp configuracion;

    public TareaAvisosWhatsApp(ServicioEnvioAutomatico servicioEnvio, ConfiguracionWhatsApp configuracion) {
        this.servicioEnvio = servicioEnvio;
        this.configuracion = configuracion;
    }

    @Scheduled(initialDelay = 10_000, fixedDelayString = "${sicaqr.whatsapp.intervalo-ms:5000}")
    public void ejecutar() {
        if (!configuracion.automatico()) {
            return;
        }
        try {
            int enviados = servicioEnvio.enviarPendientes(LocalDateTime.now());
            if (enviados > 0) {
                log.info("Avisos por WhatsApp: {} enviados", enviados);
            }
        } catch (RuntimeException e) {
            log.error("No se pudo completar el envío automático de avisos", e);
        }
    }
}
