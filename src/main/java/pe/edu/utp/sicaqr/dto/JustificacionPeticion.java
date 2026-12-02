package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/**
 * Justificación que el apoderado presentó en dirección y que el administrador registra
 * ya aprobada (RF-05).
 *
 * @param dni   DNI del estudiante
 * @param fecha día de la tardanza o inasistencia
 */
public record JustificacionPeticion(String dni, LocalDate fecha, String motivo, String observacion) {
}
