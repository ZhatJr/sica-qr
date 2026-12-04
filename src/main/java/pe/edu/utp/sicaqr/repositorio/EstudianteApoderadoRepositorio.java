package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Estudiante;
import pe.edu.utp.sicaqr.modelo.EstudianteApoderado;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio de la entidad {@link EstudianteApoderado}.
 */
@Repository
public interface EstudianteApoderadoRepositorio extends JpaRepository<EstudianteApoderado, Long> {

    /** Apoderado principal activo del estudiante: destinatario de los avisos. */
    Optional<EstudianteApoderado> findFirstByEstudianteAndEsPrincipalTrueAndActivoTrue(Estudiante estudiante);

    /** Apoderados activos del estudiante. */
    List<EstudianteApoderado> findByEstudianteAndActivoTrue(Estudiante estudiante);
}
