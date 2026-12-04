package pe.edu.utp.sicaqr.servicio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Tarea programada del cierre diario.
 * De lunes a viernes, cada 5 minutos entre las 7:00 y las 17:55, revisa si ya pasó
 * la hora de corte de cada nivel y genera las inasistencias pendientes.
 * El servicio es idempotente, así que repetir la revisión no duplica registros.
 */
@Component
public class TareaCierreDiario {

    private static final Logger log = LoggerFactory.getLogger(TareaCierreDiario.class);

    private final ServicioCierreDiario servicioCierreDiario;
    private final ServicioAlertas servicioAlertas;

    public TareaCierreDiario(ServicioCierreDiario servicioCierreDiario, ServicioAlertas servicioAlertas) {
        this.servicioCierreDiario = servicioCierreDiario;
        this.servicioAlertas = servicioAlertas;
    }

    @Scheduled(cron = "0 */5 7-17 * * MON-FRI", zone = "America/Lima")
    public void ejecutar() {
        try {
            int creadas = servicioCierreDiario.generarInasistencias(LocalDate.now(), LocalDateTime.now(), null);
            if (creadas > 0) {
                log.info("Cierre diario: {} inasistencias generadas", creadas);
                servicioAlertas.evaluarMes(LocalDate.now());
            }
        } catch (RuntimeException e) {
            log.error("No se pudo completar el cierre diario", e);
        }
    }
}
