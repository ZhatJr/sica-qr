package pe.edu.utp.sicaqr.dto;

import java.time.LocalDateTime;

/**
 * Lectura de un código QR enviada desde el registro de ingreso (V04).
 *
 * @param token              texto leído del código QR
 * @param capturadoEn        fecha y hora de la lectura en el dispositivo
 * @param uuidSincronizacion identificador único del envío, evita duplicados al reenviar
 * @param enviadoEn          fecha y hora del envío según el dispositivo; permite medir
 *                           el desfase de su reloj respecto al servidor
 */
public record RegistroQrPeticion(String token, LocalDateTime capturadoEn, String uuidSincronizacion,
                                 LocalDateTime enviadoEn) {
}
