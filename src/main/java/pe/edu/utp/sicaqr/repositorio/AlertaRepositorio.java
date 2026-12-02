package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Alerta;
import pe.edu.utp.sicaqr.modelo.Matricula;

import java.time.LocalDate;
import java.util.List;

/**
 * Repositorio de la entidad {@link Alerta}.
 */
@Repository
public interface AlertaRepositorio extends JpaRepository<Alerta, Long> {

    List<Alerta> findAllByOrderByGeneradaEnDesc();

    /** Controla que cada nivel de alerta se genere una sola vez por mes. */
    boolean existsByMatriculaAndTipoAndNivelAndMesReferencia(Matricula matricula, String tipo,
                                                             String nivel, LocalDate mesReferencia);
}
