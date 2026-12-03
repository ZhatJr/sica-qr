package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio de la entidad {@link Notificacion}.
 */
@Repository
public interface NotificacionRepositorio extends JpaRepository<Notificacion, Long> {

    List<Notificacion> findAllByOrderByCreadaEnDesc();

    /** Avisos de un registro en un estado (para anular los pendientes). */
    List<Notificacion> findByRegistroAndEstado(RegistroAsistencia registro, String estado);

    /** Avisos en un estado, del más antiguo al más reciente (cola de envío). */
    List<Notificacion> findByEstadoOrderByCreadaEnAsc(String estado);

    /** Avisos en un estado creados desde una hora (envío automático de los avisos del día). */
    List<Notificacion> findByEstadoAndCreadaEnGreaterThanEqualOrderByCreadaEnAsc(String estado, LocalDateTime desde);

    /** Avisos en alguno de los estados, creados entre dos momentos (descartar desde la cola). */
    List<Notificacion> findByEstadoInAndCreadaEnBetween(List<String> estados, LocalDateTime desde, LocalDateTime hasta);

    long countByEstado(String estado);

    /** Avisos en un estado creados desde un momento (monitoreo: fallidos y pendientes del día). */
    long countByEstadoAndCreadaEnGreaterThanEqual(String estado, LocalDateTime desde);

    /** Avisos de un registro de asistencia. */
    List<Notificacion> findByRegistro(RegistroAsistencia registro);
}
