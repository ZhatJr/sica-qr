package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Justificacion;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio de la entidad {@link Justificacion}.
 */
@Repository
public interface JustificacionRepositorio extends JpaRepository<Justificacion, Long> {

    List<Justificacion> findAllByOrderByPresentadaEnDesc();

    /** Justificaciones de un conjunto de registros en el estado indicado. */
    List<Justificacion> findByRegistroInAndEstado(Collection<RegistroAsistencia> registros, String estado);

    /** Justificación vigente (pendiente o aprobada) de un registro. */
    Optional<Justificacion> findFirstByRegistroAndEstadoIn(RegistroAsistencia registro, Collection<String> estados);

    /** Justificaciones pendientes o aprobadas de varios registros, para armar la lista "Por justificar". */
    List<Justificacion> findByRegistroInAndEstadoIn(Collection<RegistroAsistencia> registros, Collection<String> estados);
}
