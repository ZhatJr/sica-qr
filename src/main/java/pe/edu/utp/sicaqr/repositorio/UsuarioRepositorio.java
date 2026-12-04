package pe.edu.utp.sicaqr.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pe.edu.utp.sicaqr.modelo.Usuario;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio de la entidad {@link Usuario}.
 */
@Repository
public interface UsuarioRepositorio extends JpaRepository<Usuario, Long> {

    /** Busca una cuenta por su nombre de usuario. */
    Optional<Usuario> findByNombreUsuario(String nombreUsuario);

    boolean existsByNombreUsuario(String nombreUsuario);

    boolean existsByCorreoIgnoreCase(String correo);

    /** Cuentas ordenadas por apellidos, para la pantalla de usuarios. */
    List<Usuario> findAllByOrderByApellidosAscNombresAsc();

    /** Cuentas activas de un rol (por ejemplo, los docentes para asignar secciones). */
    List<Usuario> findByRolNombreAndActivoTrueOrderByApellidosAsc(String rol);
}
