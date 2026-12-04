package pe.edu.utp.sicaqr.dto;

/**
 * Cómo salen los avisos por WhatsApp (V06).
 *
 * @param automatico   true si salen solos por la Cloud API de Meta; false si los envía el auxiliar
 * @param numeroDemo   celular al que van todos los avisos en una demostración, o null
 * @param conPlantilla true si se usa una plantilla aprobada en Meta
 * @param avisaIngreso true si también se avisa el ingreso puntual
 */
public record EstadoEnvioDto(boolean automatico, String numeroDemo, boolean conPlantilla, boolean avisaIngreso) {
}
