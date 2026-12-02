package pe.edu.utp.sicaqr.dto;

import java.time.LocalDateTime;

/**
 * Aviso al apoderado (V06, RF-06).
 *
 * @param enlace enlace de WhatsApp con el mensaje listo para enviar desde el celular del colegio
 */
public record NotificacionDto(
        Long idNotificacion,
        String apoderado,
        String estudiante,
        String canal,
        String destino,
        String mensaje,
        String estado,
        Integer intentos,
        LocalDateTime creadaEn,
        String detalleError,
        String tipo,
        String enlace,
        String enviadoPor,
        LocalDateTime enviadaEn) {
}
