package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.AsignacionDto;
import pe.edu.utp.sicaqr.dto.AsignacionPeticion;
import pe.edu.utp.sicaqr.dto.AuditoriaDto;
import pe.edu.utp.sicaqr.dto.ConfiguracionDto;
import pe.edu.utp.sicaqr.dto.DiaCalendarioDto;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;

import java.time.LocalDate;
import java.util.List;

/** Secciones y tutores, configuración del horario, calendario escolar y auditoría (V11 a V13). */
public interface ServicioInstitucional {

    List<AsignacionDto> listarAsignaciones();

    AsignacionDto asignar(AsignacionPeticion peticion, UsuarioSesion administrador, String ip);

    /** Quita la asignación; se conserva desactivada para el historial. */
    void quitarAsignacion(Long idAsignacion, UsuarioSesion administrador, String ip);

    /** Configuración general y las de cada nivel que tenga horario propio. */
    List<ConfiguracionDto> listarConfiguracion();

    /** Guarda la configuración general (nivel null) o la de un nivel. */
    ConfiguracionDto guardarConfiguracion(ConfiguracionDto datos, UsuarioSesion administrador, String ip);

    /** El nivel vuelve a usar la configuración general. */
    void quitarConfiguracionNivel(String nivelEducativo, UsuarioSesion administrador, String ip);

    List<DiaCalendarioDto> calendario(int anio, int mes);

    /**
     * Marca un día con o sin clases. Si se marca sin clases un día en que ya se generaron
     * inasistencias automáticas, estas se retiran junto con sus avisos no enviados.
     */
    DiaCalendarioDto guardarDia(LocalDate fecha, boolean esLaborable, String descripcion,
                                UsuarioSesion administrador, String ip);

    List<AuditoriaDto> auditoria(LocalDate desde, LocalDate hasta);
}
