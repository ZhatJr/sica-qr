package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Datos del envío automático por WhatsApp (Cloud API de Meta, RF-09).
 * Se definen en config/application.properties, que no se sube al repositorio.
 * Sin token o sin el identificador del número, los avisos se envían a mano (modo manual).
 */
@Component
public class ConfiguracionWhatsApp {

    private static final Logger log = LoggerFactory.getLogger(ConfiguracionWhatsApp.class);

    private final String token;
    private final String numeroId;
    private final String numeroDemo;
    private final String plantilla;
    private final String idioma;
    private final String url;
    private final JdbcTemplate jdbc;

    /** El aviso del ingreso puntual necesita el script bd/03 (tipo PUNTUAL en la tabla notificacion). */
    private boolean tablaAceptaPuntual;

    public ConfiguracionWhatsApp(@Value("${sicaqr.whatsapp.token:}") String token,
                                 @Value("${sicaqr.whatsapp.numero-id:}") String numeroId,
                                 @Value("${sicaqr.whatsapp.numero-demo:}") String numeroDemo,
                                 @Value("${sicaqr.whatsapp.plantilla:}") String plantilla,
                                 @Value("${sicaqr.whatsapp.idioma:es}") String idioma,
                                 @Value("${sicaqr.whatsapp.url:https://graph.facebook.com/v25.0}") String url,
                                 JdbcTemplate jdbc) {
        this.token = StringUtils.trimToEmpty(token);
        this.numeroId = StringUtils.trimToEmpty(numeroId);
        this.numeroDemo = StringUtils.trimToEmpty(numeroDemo);
        this.plantilla = StringUtils.trimToEmpty(plantilla);
        this.idioma = StringUtils.defaultIfBlank(idioma, "es").trim();
        this.url = StringUtils.removeEnd(StringUtils.trimToEmpty(url), "/");
        this.jdbc = jdbc;
    }

    /** Al iniciar, revisa si la base ya acepta avisos de tipo PUNTUAL y deja constancia del modo. */
    @EventListener(ApplicationReadyEvent.class)
    public void revisarAlIniciar() {
        try {
            String regla = jdbc.queryForObject(
                    "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'ck_notificacion_tipo'",
                    String.class);
            tablaAceptaPuntual = regla != null && regla.contains("PUNTUAL");
        } catch (RuntimeException e) {
            tablaAceptaPuntual = false;
        }
        if (!automatico()) {
            log.info("Avisos por WhatsApp: modo manual (sin token de Meta en config/application.properties)");
            return;
        }
        log.info("Avisos por WhatsApp: envío automático activo{}",
                modoDemostracion() ? " · demostración: todos los avisos van al " + numeroDemo : "");
        if (!tablaAceptaPuntual) {
            log.warn("Para avisar también los ingresos puntuales, ejecute bd/03_SICA_QR_avisos_automaticos.sql");
        }
        if (modoDemostracion() && !ServicioNotificacion.celularValido(numeroDemo)) {
            log.warn("sicaqr.whatsapp.numero-demo no es un celular válido: {}", numeroDemo);
        }
    }

    /** Hay token y número de Meta: los avisos salen solos. */
    public boolean automatico() {
        return !token.isEmpty() && !numeroId.isEmpty();
    }

    /** Demostración en clase: todos los avisos van a un mismo celular. */
    public boolean modoDemostracion() {
        return automatico() && !numeroDemo.isEmpty();
    }

    /** En modo automático también se avisa el ingreso puntual (RF-09). */
    public boolean avisaIngresoPuntual() {
        return automatico() && tablaAceptaPuntual;
    }

    public String token() {
        return token;
    }

    public String numeroId() {
        return numeroId;
    }

    public String numeroDemo() {
        return numeroDemo;
    }

    /** Nombre de la plantilla aprobada en Meta; vacío = mensaje de texto libre. */
    public String plantilla() {
        return plantilla;
    }

    public String idioma() {
        return idioma;
    }

    public String url() {
        return url;
    }
}
