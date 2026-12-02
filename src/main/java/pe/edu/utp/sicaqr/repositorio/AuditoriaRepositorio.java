package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Auditoria;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio de la entidad {@link Auditoria}.
 */
@Repository
public interface AuditoriaRepositorio extends JpaRepository<Auditoria, Long> {

    /** Últimas 300 entradas de un rango de fechas. */
    List<Auditoria> findTop300ByRealizadoEnBetweenOrderByRealizadoEnDesc(LocalDateTime desde, LocalDateTime hasta);
}
