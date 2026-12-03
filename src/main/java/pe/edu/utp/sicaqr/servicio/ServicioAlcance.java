package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.repositorio.AsignacionDocenteRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.AccesoDenegadoException;
import pe.edu.utp.sicaqr.seguridad.Roles;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Secciones que cada usuario puede consultar.
 * El docente ve solo las secciones que tiene asignadas en el año escolar activo;
 * administrador, auxiliar y dirección ven todas.
 */
@Service
public class ServicioAlcance {

    private final AsignacionDocenteRepositorio asignacionRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;

    public ServicioAlcance(AsignacionDocenteRepositorio asignacionRepositorio,
                           PeriodoAcademicoRepositorio periodoRepositorio,
                           UsuarioRepositorio usuarioRepositorio) {
        this.asignacionRepositorio = asignacionRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
    }

    /**
     * Secciones permitidas.
     *
     * @return vacío si el usuario puede ver todas; si no, los identificadores de sus secciones
     */
    @Transactional(readOnly = true)
    public Optional<Set<Long>> seccionesPermitidas(UsuarioSesion usuario) {
        if (!Roles.DOCENTE.equals(usuario.rol())) {
            return Optional.empty();
        }
        Set<Long> secciones = periodoRepositorio.findByEstado("ACTIVO")
                .map(periodo -> asignacionRepositorio
                        .findByUsuarioAndPeriodoAndActivoTrue(
                                usuarioRepositorio.getReferenceById(usuario.idUsuario()), periodo)
                        .stream()
                        .map(a -> a.getSeccion().getIdSeccion())
                        .collect(Collectors.toSet()))
                .orElse(Set.of());
        return Optional.of(secciones);
    }

    /** Indica si el usuario es el tutor de la sección en el año escolar activo. */
    @Transactional(readOnly = true)
    public boolean esTutor(UsuarioSesion usuario, Long idSeccion) {
        return periodoRepositorio.findByEstado("ACTIVO")
                .map(periodo -> asignacionRepositorio
                        .findByUsuarioAndPeriodoAndActivoTrue(
                                usuarioRepositorio.getReferenceById(usuario.idUsuario()), periodo)
                        .stream()
                        .anyMatch(a -> "TUTOR".equals(a.getTipo()) && a.getSeccion().getIdSeccion().equals(idSeccion)))
                .orElse(false);
    }

    /** Indica si el usuario puede consultar la sección. */
    public boolean puedeVer(UsuarioSesion usuario, Long idSeccion) {
        return seccionesPermitidas(usuario).map(s -> s.contains(idSeccion)).orElse(true);
    }

    /**
     * Verifica el acceso a una sección.
     *
     * @throws AccesoDenegadoException si la sección no está asignada al docente
     */
    public void verificar(UsuarioSesion usuario, Long idSeccion) {
        if (idSeccion != null && !puedeVer(usuario, idSeccion)) {
            throw new AccesoDenegadoException();
        }
    }
}
