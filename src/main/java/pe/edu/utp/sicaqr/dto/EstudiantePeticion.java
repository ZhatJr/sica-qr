package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;

/**
 * Registro o modificación de un estudiante con su apoderado principal y su sección.
 *
 * @param consentimiento el apoderado firmó el formato de consentimiento para el tratamiento
 *                       de los datos del menor; sin él no se registra (Ley N.° 29733)
 */
public record EstudiantePeticion(
        String dni,
        String nombres,
        String apellidos,
        LocalDate fechaNacimiento,
        Long idSeccion,
        String apoderadoDni,
        String apoderadoNombres,
        String apoderadoApellidos,
        String apoderadoTelefono,
        String parentesco,
        boolean consentimiento) {
}
