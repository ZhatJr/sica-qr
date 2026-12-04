package pe.edu.utp.sicaqr.dto;

/** Atención de una alerta (RF-09). El estado es EN_ATENCION o ATENDIDA. */
public record SeguimientoPeticion(String estado, String observacion) {
}
