package pe.edu.utp.sicaqr.dto;

/**
 * Datos que ve el auxiliar antes de confirmar un registro por DNI (RF-10).
 *
 * @param registroHoy texto con el ingreso que ya tiene hoy, o null si aún no registra
 */
public record VerificacionDniDto(
        String dni,
        String codigo,
        String nombreCompleto,
        String seccion,
        String fotoUrl,
        String registroHoy) {
}
