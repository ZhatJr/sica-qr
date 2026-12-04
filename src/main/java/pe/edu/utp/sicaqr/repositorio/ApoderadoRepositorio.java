package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Apoderado;

import java.util.Optional;

/**
 * Repositorio de la entidad {@link Apoderado}.
 */
@Repository
public interface ApoderadoRepositorio extends JpaRepository<Apoderado, Long> {

    /** Un apoderado puede tener varios hijos: se reutiliza por su DNI. */
    Optional<Apoderado> findByDni(String dni);
}
