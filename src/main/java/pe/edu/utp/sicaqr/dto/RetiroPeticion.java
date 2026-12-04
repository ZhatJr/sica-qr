package pe.edu.utp.sicaqr.dto;

/** Retiro o traslado del estudiante durante el año. El estado es RETIRADA o TRASLADADA. */
public record RetiroPeticion(String estado, String motivo) {
}
