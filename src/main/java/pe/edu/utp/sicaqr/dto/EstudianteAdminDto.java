package pe.edu.utp.sicaqr.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Estudiante con su matrícula del año activo y su apoderado principal (V10).
 *
 * @param consentimientoEn fecha en que el apoderado firmó el consentimiento de datos (Ley N.° 29733)
 */
public record EstudianteAdminDto(
        Long idEstudiante,
        String codigo,
        String dni,
        String nombres,
        String apellidos,
        LocalDate fechaNacimiento,
        boolean tieneFoto,
        Long idMatricula,
        Long idSeccion,
        String seccion,
        String estadoMatricula,
        String apoderadoDni,
        String apoderadoNombres,
        String apoderadoApellidos,
        String apoderadoTelefono,
        String parentesco,
        LocalDateTime consentimientoEn,
        String estadoCredencial) {
}
