package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/**
 * Descartar los avisos que no se van a enviar (V06): pendientes y fallidos creados
 * entre dos fechas. Sin «desde», toma todos los anteriores a «hasta».
 */
public record DescartePeticion(LocalDate desde, LocalDate hasta) {
}
