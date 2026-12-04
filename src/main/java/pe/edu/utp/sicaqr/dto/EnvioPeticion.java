package pe.edu.utp.sicaqr.dto;

/** Resultado del envío manual de un aviso por WhatsApp: enviado o no, y el motivo si falló. */
public record EnvioPeticion(boolean enviado, String detalle) {
}
