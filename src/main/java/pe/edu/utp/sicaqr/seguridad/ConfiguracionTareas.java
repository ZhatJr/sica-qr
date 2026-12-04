package pe.edu.utp.sicaqr.seguridad;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Activa las tareas programadas del sistema (cierre diario del registro de ingreso).
 */
@Configuration
@EnableScheduling
public class ConfiguracionTareas {
}
