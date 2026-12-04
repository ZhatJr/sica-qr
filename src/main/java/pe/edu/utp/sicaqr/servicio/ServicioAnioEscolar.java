package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.PeriodoDto;
import pe.edu.utp.sicaqr.dto.PromocionEstudianteDto;
import pe.edu.utp.sicaqr.dto.PromocionPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;

import java.time.LocalDate;
import java.util.List;

/**
 * Cambio de año escolar (V14). No se borra nada: se abre un año nuevo con matrículas
 * nuevas y el año anterior queda cerrado, solo para consulta.
 */
public interface ServicioAnioEscolar {

    List<PeriodoDto> listar();

    /** Crea el año como PLANIFICADO, copia el horario del año activo y arma su calendario (lunes a viernes). */
    PeriodoDto crear(int anio, LocalDate inicio, LocalDate fin, UsuarioSesion administrador, String ip);

    /** Estudiantes con matrícula activa en una sección del año activo. */
    List<PromocionEstudianteDto> estudiantesParaPromover(Long idPeriodoNuevo, Long idSeccionOrigen);

    /** Matricula en el año nuevo a los estudiantes seleccionados; los demás se tratan aparte. */
    int promover(Long idPeriodoNuevo, PromocionPeticion peticion, UsuarioSesion administrador, String ip);

    /**
     * Activa el año nuevo: el año activo pasa a CERRADO, sus matrículas activas a FINALIZADA
     * y las credenciales de quienes no tienen matrícula en el año nuevo, a VENCIDA.
     */
    PeriodoDto activar(Long idPeriodoNuevo, UsuarioSesion administrador, String ip);

    /**
     * Cancela un año que todavía está en planificación: borra sus matrículas, su calendario
     * y su horario. El año activo no cambia. Un año ya activado no se puede cancelar.
     */
    void cancelar(Long idPeriodoNuevo, UsuarioSesion administrador, String ip);

    /** Quita del año en planificación a un estudiante matriculado por error. */
    void quitarMatricula(Long idPeriodoNuevo, Long idEstudiante, UsuarioSesion administrador, String ip);
}
