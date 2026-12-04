package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.EstudianteAdminDto;
import pe.edu.utp.sicaqr.dto.EstudiantePeticion;
import pe.edu.utp.sicaqr.dto.RetiroPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;

import java.util.List;

/** Registro de estudiantes, apoderados y matrículas (V10). */
public interface ServicioEstudiantes {

    /** Estudiantes con su matrícula del año activo; opcionalmente de una sección. */
    List<EstudianteAdminDto> listar(Long idSeccion);

    /**
     * Registra al estudiante, su apoderado principal y su matrícula en el año activo,
     * y le emite la credencial QR.
     */
    EstudianteAdminDto registrar(EstudiantePeticion peticion, UsuarioSesion administrador, String ip);

    /** Corrige los datos del estudiante o del apoderado, o lo cambia de sección. */
    EstudianteAdminDto actualizar(Long idEstudiante, EstudiantePeticion peticion, UsuarioSesion administrador, String ip);

    /** Retiro o traslado: cierra la matrícula y revoca la credencial. */
    EstudianteAdminDto retirar(Long idEstudiante, RetiroPeticion peticion, UsuarioSesion administrador, String ip);

    /** Guarda la foto del estudiante (JPG o PNG, máximo 2 MB). */
    void guardarFoto(Long idEstudiante, byte[] contenido, String tipo, UsuarioSesion administrador, String ip);

    /** Quita la foto del estudiante y borra el archivo. */
    void eliminarFoto(Long idEstudiante, UsuarioSesion administrador, String ip);

    /** Foto del estudiante, o null si no tiene. */
    byte[] leerFoto(Long idEstudiante);
}
