package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.CalendarioEscolar;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio de la entidad {@link CalendarioEscolar}.
 */
@Repository
public interface CalendarioEscolarRepositorio extends JpaRepository<CalendarioEscolar, Long> {

    Optional<CalendarioEscolar> findByPeriodoAndFecha(PeriodoAcademico periodo, LocalDate fecha);

    /** Días de un rango, en orden. */
    List<CalendarioEscolar> findByPeriodoAndFechaBetweenOrderByFechaAsc(PeriodoAcademico periodo,
                                                                       LocalDate desde, LocalDate hasta);

    /** Borra lo creado para un año que todavía está en planificación (al cancelarlo). */
    void deleteByPeriodo(PeriodoAcademico periodo);
}
