package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Envío automático de los avisos del día por la Cloud API de WhatsApp (RF-09).
 * Toma los avisos pendientes de hoy, los envía y deja el resultado en la bitácora:
 * ENVIADA si Meta lo aceptó, FALLIDA con el motivo si lo rechazó (el auxiliar puede
 * reintentarlo a mano). Si no hay conexión, el aviso sigue pendiente y se reintenta solo.
 * Los avisos de días anteriores, o de faltas de otros días, no salen solos: se revisan en la cola.
 */
@Service
public class ServicioEnvioAutomatico {

    private static final Logger log = LoggerFactory.getLogger(ServicioEnvioAutomatico.class);

    /** Máximo de avisos por vuelta, para no superar el límite de envíos de Meta. */
    static final int MAXIMO_POR_VUELTA = 10;

    private final NotificacionRepositorio notificacionRepositorio;
    private final ConfiguracionWhatsApp configuracion;
    private final ClienteWhatsApp cliente;

    public ServicioEnvioAutomatico(NotificacionRepositorio notificacionRepositorio,
                                   ConfiguracionWhatsApp configuracion,
                                   ClienteWhatsApp cliente) {
        this.notificacionRepositorio = notificacionRepositorio;
        this.configuracion = configuracion;
        this.cliente = cliente;
    }

    /**
     * Envía los avisos pendientes de hoy.
     *
     * Sin una transacción que abarque toda la vuelta: cada aviso se guarda apenas se envía,
     * así un error con otro aviso no hace que se repitan los mensajes ya enviados.
     *
     * @param ahora hora actual del servidor
     * @return cantidad de avisos que Meta aceptó
     */
    public int enviarPendientes(LocalDateTime ahora) {
        if (!configuracion.automatico()) {
            return 0;
        }
        List<Notificacion> cola = notificacionRepositorio
                .findByEstadoAndCreadaEnGreaterThanEqualOrderByCreadaEnAsc(
                        ServicioNotificacion.PENDIENTE, ahora.toLocalDate().atStartOfDay())
                .stream()
                .filter(aviso -> esDeHoy(aviso, ahora.toLocalDate()) && seEnviaSolo(aviso))
                .limit(MAXIMO_POR_VUELTA)
                .toList();

        int enviados = 0;
        for (Notificacion aviso : cola) {
            String celular = configuracion.modoDemostracion()
                    ? configuracion.numeroDemo()
                    : StringUtils.defaultIfBlank(aviso.getApoderado().getTelefono(), aviso.getDestino());

            ClienteWhatsApp.Resultado resultado = ServicioNotificacion.celularValido(celular)
                    ? cliente.enviar(celular, aviso.getMensaje())
                    : new ClienteWhatsApp.Resultado(false, false, "Celular no válido: corríjalo en Estudiantes");

            if (resultado.reintentar()) {
                // Sin internet o Meta pidió esperar: queda pendiente para la próxima vuelta
                log.warn("Avisos por WhatsApp: {}", resultado.detalle());
                break;
            }
            aviso.setNumeroIntentos(aviso.getNumeroIntentos() + 1);
            aviso.setCanal("WHATSAPP");
            aviso.setDestino(celular);
            if (resultado.enviado()) {
                aviso.setEstado(ServicioNotificacion.ENVIADA);
                aviso.setEnviadaEn(LocalDateTime.now());
                aviso.setDetalleError(null);
                enviados++;
            } else {
                aviso.setEstado(ServicioNotificacion.FALLIDA);
                aviso.setDetalleError(StringUtils.left(resultado.detalle(), 250));
            }
            notificacionRepositorio.save(aviso);
        }
        return enviados;
    }

    /**
     * Solo sale solo el aviso de la asistencia de hoy: si se generan faltas de días pasados
     * con el cierre manual, sus avisos quedan en la cola para revisarlos. Las alertas no
     * tienen fecha de asistencia y salen el día en que se generan.
     */
    private static boolean esDeHoy(Notificacion aviso, LocalDate hoy) {
        return aviso.getRegistro() == null || hoy.equals(aviso.getRegistro().getFechaAsistencia());
    }

    /**
     * En una demostración solo salen solos los avisos de los ingresos que se registran
     * (QR o DNI, también si llegó después del corte): así las inasistencias del cierre
     * diario y las alertas no llenan el celular de prueba con un mensaje por cada
     * estudiante. Fuera de la demostración salen todos.
     */
    private boolean seEnviaSolo(Notificacion aviso) {
        if (!configuracion.modoDemostracion()) {
            return true;
        }
        RegistroAsistencia registro = aviso.getRegistro();
        return registro != null
                && (!"AUTOMATICO".equals(registro.getMetodoRegistro()) || registro.getIngresoTardioEn() != null);
    }
}
