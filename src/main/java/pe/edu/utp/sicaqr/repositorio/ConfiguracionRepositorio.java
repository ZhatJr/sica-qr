package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;

import java.util.List;

/**
 * Repositorio de la entidad {@link Configuracion}.
 */
@Repository
public interface ConfiguracionRepositorio extends JpaRepository<Configuracion, Long> {

    /**
     * Configuraciones activas del periodo: una general (sin nivel) y, opcionalmente,
     * una por nivel educativo.
     */
    List<Configuracion> findByPeriodoAndActivoTrue(PeriodoAcademico periodo);

    /** Borra lo creado para un año que todavía está en planificación (al cancelarlo). */
    void deleteByPeriodo(PeriodoAcademico periodo);
}
