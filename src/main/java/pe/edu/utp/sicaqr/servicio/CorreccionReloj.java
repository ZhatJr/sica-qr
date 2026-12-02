package pe.edu.utp.sicaqr.servicio;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Corrección de la hora de lectura según el reloj del dispositivo.
 * <p>
 * El celular envía la hora en que leyó el QR ({@code capturadoEn}) y la hora en que
 * envía la lectura ({@code enviadoEn}), ambas con su propio reloj. La diferencia entre
 * {@code enviadoEn} y la hora del servidor es el desfase del reloj del celular; se suma
 * a la hora de lectura para obtener la hora real. Si el desfase supera el máximo
 * permitido, la lectura queda marcada para revisión.
 */
public final class CorreccionReloj {

    private CorreccionReloj() {
    }

    /**
     * Resultado de la corrección.
     *
     * @param capturadoEn      hora de lectura ya corregida (nunca posterior a la del servidor)
     * @param requiereRevision el desfase del reloj superó el máximo permitido
     */
    public record Resultado(LocalDateTime capturadoEn, boolean requiereRevision) {
    }

    /**
     * Corrige la hora de lectura.
     *
     * @param capturadoEn         hora de lectura según el dispositivo (null = ahora)
     * @param enviadoEn           hora de envío según el dispositivo (null = sin corrección)
     * @param ahora               hora del servidor
     * @param desfaseMaximoMinutos diferencia máxima aceptada entre ambos relojes
     */
    public static Resultado corregir(LocalDateTime capturadoEn, LocalDateTime enviadoEn,
                                     LocalDateTime ahora, int desfaseMaximoMinutos) {
        if (capturadoEn == null) {
            return new Resultado(ahora, false);
        }

        LocalDateTime corregida = capturadoEn;
        boolean revision = false;

        if (enviadoEn != null) {
            Duration desfase = Duration.between(enviadoEn, ahora);
            corregida = capturadoEn.plus(desfase);
            revision = desfase.abs().toMinutes() > desfaseMaximoMinutos;
        } else if (capturadoEn.isAfter(ahora.plusMinutes(desfaseMaximoMinutos))) {
            // Sin hora de envío solo se detecta un reloj adelantado
            revision = true;
        }

        // La lectura nunca puede quedar en el futuro
        if (corregida.isAfter(ahora)) {
            corregida = ahora;
        }
        return new Resultado(corregida, revision);
    }
}
