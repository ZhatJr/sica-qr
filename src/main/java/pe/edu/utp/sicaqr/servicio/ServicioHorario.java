package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.repositorio.ConfiguracionRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import java.util.List;

/**
 * Selección del horario que rige a un nivel educativo.
 * Si el nivel tiene configuración propia se usa esa; si no, la general del periodo.
 */
@Service
public class ServicioHorario {

    private final ConfiguracionRepositorio configuracionRepositorio;

    public ServicioHorario(ConfiguracionRepositorio configuracionRepositorio) {
        this.configuracionRepositorio = configuracionRepositorio;
    }

    /**
     * Configuración que se aplica a un nivel en el periodo.
     *
     * @param nivelEducativo INICIAL, PRIMARIA o SECUNDARIA
     * @throws ReglaNegocioException si el periodo no tiene configuración activa
     */
    @Transactional(readOnly = true)
    public Configuracion configuracionDe(PeriodoAcademico periodo, String nivelEducativo) {
        List<Configuracion> activas = configuracionRepositorio.findByPeriodoAndActivoTrue(periodo);

        return activas.stream()
                .filter(c -> nivelEducativo != null && nivelEducativo.equals(c.getNivelEducativo()))
                .findFirst()
                .or(() -> activas.stream().filter(c -> c.getNivelEducativo() == null).findFirst())
                .orElseThrow(() -> new ReglaNegocioException("No hay una configuración de horario activa"));
    }

    /** Configuración general del periodo (la que no tiene nivel). */
    @Transactional(readOnly = true)
    public Configuracion configuracionGeneral(PeriodoAcademico periodo) {
        return configuracionDe(periodo, null);
    }
}
