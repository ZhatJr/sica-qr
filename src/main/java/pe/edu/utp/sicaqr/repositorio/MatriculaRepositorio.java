package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Estudiante;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.Seccion;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio de la entidad {@link Matricula}.
 */
@Repository
public interface MatriculaRepositorio extends JpaRepository<Matricula, Long> {

    /** Matrícula de un estudiante en un periodo, filtrada por estado. */
    Optional<Matricula> findByEstudianteAndPeriodoAndEstado(Estudiante estudiante,
                                                            PeriodoAcademico periodo,
                                                            String estado);

    long countByPeriodoAndEstado(PeriodoAcademico periodo, String estado);

    /** Matrículas de un periodo en el estado indicado. */
    List<Matricula> findByPeriodoAndEstado(PeriodoAcademico periodo, String estado);

    /** Matrícula del estudiante en el periodo, en cualquier estado (solo hay una por periodo). */
    Optional<Matricula> findByEstudianteAndPeriodo(Estudiante estudiante, PeriodoAcademico periodo);

    /** Matrículas de una sección en un periodo. */
    List<Matricula> findBySeccionAndPeriodo(Seccion seccion, PeriodoAcademico periodo);

    /** Borra lo creado para un año que todavía está en planificación (al cancelarlo). */
    void deleteByPeriodo(PeriodoAcademico periodo);
}
