package pe.edu.utp.sicaqr.monitoreo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Mantenimiento preventivo automático: todos los días a las 2:30 a. m. (hora de Perú). */
@Component
public class TareaMantenimiento {

    private static final Logger log = LoggerFactory.getLogger(TareaMantenimiento.class);

    private final ServicioMantenimiento servicioMantenimiento;

    public TareaMantenimiento(ServicioMantenimiento servicioMantenimiento) {
        this.servicioMantenimiento = servicioMantenimiento;
    }

    @Scheduled(cron = "${sicaqr.mantenimiento.cron:0 30 2 * * *}", zone = "America/Lima")
    public void ejecutar() {
        try {
            servicioMantenimiento.ejecutar(LocalDateTime.now(), null, null);
        } catch (RuntimeException e) {
            log.error("MANTENIMIENTO · No se pudo completar el mantenimiento nocturno", e);
        }
    }
}
