package pe.edu.utp.sicaqr.dto;

/**
 * Decisión de la dirección o del tutor sobre una justificación pendiente (RF-06).
 *
 * @param aprobar    true para aprobarla, false para rechazarla
 * @param comentario motivo del rechazo (obligatorio al rechazar)
 */
public record RevisionPeticion(boolean aprobar, String comentario) {
}
