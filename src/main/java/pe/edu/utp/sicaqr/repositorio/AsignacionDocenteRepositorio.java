package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.AsignacionDocente;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.Seccion;
import pe.edu.utp.sicaqr.modelo.Usuario;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio de la entidad {@link AsignacionDocente}.
 */
@Repository
public interface AsignacionDocenteRepositorio extends JpaRepository<AsignacionDocente, Long> {

    /** Secciones activas de un docente en un periodo. */
    List<AsignacionDocente> findByUsuarioAndPeriodoAndActivoTrue(Usuario usuario, PeriodoAcademico periodo);

    /** Asignaciones activas de un periodo, para la pantalla de secciones y tutores. */
    List<AsignacionDocente> findByPeriodoAndActivoTrue(PeriodoAcademico periodo);

    /** Tutor activo de una sección en un periodo. */
    Optional<AsignacionDocente> findBySeccionAndPeriodoAndTipoAndActivoTrue(Seccion seccion,
                                                                          PeriodoAcademico periodo,
                                                                          String tipo);

    Optional<AsignacionDocente> findByUsuarioAndSeccionAndPeriodo(Usuario usuario,
                                                                 Seccion seccion,
                                                                 PeriodoAcademico periodo);

    /** Borra lo creado para un año que todavía está en planificación (al cancelarlo). */
    void deleteByPeriodo(PeriodoAcademico periodo);
}
