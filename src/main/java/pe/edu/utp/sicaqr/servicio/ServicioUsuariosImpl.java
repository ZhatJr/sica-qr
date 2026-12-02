package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.ClaveTemporal;
import pe.edu.utp.sicaqr.dto.UsuarioDto;
import pe.edu.utp.sicaqr.dto.UsuarioPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.modelo.Rol;
import pe.edu.utp.sicaqr.modelo.Usuario;
import pe.edu.utp.sicaqr.repositorio.RolRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;
import pe.edu.utp.sicaqr.seguridad.Roles;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Implementación de la administración de cuentas. */
@Service
public class ServicioUsuariosImpl implements ServicioUsuarios {

    private static final int MAXIMO_INTENTOS = 5;
    private static final Set<String> ROLES = Set.of(Roles.ADMINISTRADOR, Roles.AUXILIAR, Roles.DOCENTE, Roles.DIRECCION);
    // Sin caracteres que se confunden al dictarlos (0/O, 1/l/I)
    private static final String LETRAS = "abcdefghjkmnpqrstuvwxyz";
    private static final String DIGITOS = "23456789";
    private static final SecureRandom AZAR = new SecureRandom();

    private final UsuarioRepositorio usuarioRepositorio;
    private final RolRepositorio rolRepositorio;
    private final ServicioAuditoria auditoria;

    public ServicioUsuariosImpl(UsuarioRepositorio usuarioRepositorio,
                                RolRepositorio rolRepositorio,
                                ServicioAuditoria auditoria) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.rolRepositorio = rolRepositorio;
        this.auditoria = auditoria;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsuarioDto> listar() {
        return usuarioRepositorio.findAllByOrderByApellidosAscNombresAsc().stream().map(this::aDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsuarioDto> listarDocentes() {
        return usuarioRepositorio.findByRolNombreAndActivoTrueOrderByApellidosAsc(Roles.DOCENTE).stream()
                .map(this::aDto).toList();
    }

    @Override
    @Transactional
    public ClaveTemporal crear(UsuarioPeticion peticion, UsuarioSesion administrador, String ip) {
        validar(peticion);
        String nombreUsuario = peticion.nombreUsuario().trim().toLowerCase();
        if (usuarioRepositorio.existsByNombreUsuario(nombreUsuario)) {
            throw new ReglaNegocioException("Ya existe una cuenta con el usuario " + nombreUsuario);
        }
        if (usuarioRepositorio.existsByCorreoIgnoreCase(peticion.correo().trim())) {
            throw new ReglaNegocioException("Ya existe una cuenta con ese correo");
        }

        String clave = generarClave();
        Usuario usuario = new Usuario();
        usuario.setNombreUsuario(nombreUsuario);
        copiarDatos(peticion, usuario);
        usuario.setClaveHash(UtilClave.cifrar(clave));
        usuario.setDebeCambiarClave(true);
        usuarioRepositorio.save(usuario);

        auditoria.registrar(administrador.idUsuario(), "INSERT", "usuario", usuario.getIdUsuario(),
                Map.of("usuario", nombreUsuario, "rol", peticion.rol()), ip);
        return new ClaveTemporal(usuario.getIdUsuario(), nombreUsuario, clave);
    }

    @Override
    @Transactional
    public UsuarioDto actualizar(Long idUsuario, UsuarioPeticion peticion, UsuarioSesion administrador, String ip) {
        validar(peticion);
        Usuario usuario = buscar(idUsuario);

        String correo = peticion.correo().trim();
        if (!correo.equalsIgnoreCase(usuario.getCorreo()) && usuarioRepositorio.existsByCorreoIgnoreCase(correo)) {
            throw new ReglaNegocioException("Ya existe una cuenta con ese correo");
        }
        if (usuario.getIdUsuario().equals(administrador.idUsuario()) && !Roles.ADMINISTRADOR.equals(peticion.rol())) {
            throw new ReglaNegocioException("No puede quitarse a sí mismo el rol de administrador");
        }

        copiarDatos(peticion, usuario);
        usuarioRepositorio.save(usuario);
        auditoria.registrar(administrador.idUsuario(), "UPDATE", "usuario", idUsuario,
                Map.of("rol", peticion.rol()), ip);
        return aDto(usuario);
    }

    @Override
    @Transactional
    public UsuarioDto cambiarEstado(Long idUsuario, boolean activo, UsuarioSesion administrador, String ip) {
        Usuario usuario = buscar(idUsuario);
        if (!activo && usuario.getIdUsuario().equals(administrador.idUsuario())) {
            throw new ReglaNegocioException("No puede desactivar su propia cuenta");
        }
        usuario.setActivo(activo);
        usuarioRepositorio.save(usuario);
        auditoria.registrar(administrador.idUsuario(), "UPDATE", "usuario", idUsuario,
                Map.of("activo", activo), ip);
        return aDto(usuario);
    }

    @Override
    @Transactional
    public ClaveTemporal restablecerClave(Long idUsuario, UsuarioSesion administrador, String ip) {
        Usuario usuario = buscar(idUsuario);
        String clave = generarClave();
        usuario.setClaveHash(UtilClave.cifrar(clave));
        usuario.setDebeCambiarClave(true);
        usuario.setIntentosFallidos(0);
        usuarioRepositorio.save(usuario);
        auditoria.registrar(administrador.idUsuario(), "UPDATE", "usuario", idUsuario,
                Map.of("accion", "restablecimiento de contraseña"), ip);
        return new ClaveTemporal(idUsuario, usuario.getNombreUsuario(), clave);
    }

    // =====================================================

    private void validar(UsuarioPeticion p) {
        if (p == null || StringUtils.isAnyBlank(p.nombreUsuario(), p.nombres(), p.apellidos(), p.correo(), p.rol())) {
            throw new ReglaNegocioException("Complete usuario, nombres, apellidos, correo y rol");
        }
        if (!p.nombreUsuario().trim().matches("[A-Za-z0-9._]{3,50}")) {
            throw new ReglaNegocioException("El usuario debe tener de 3 a 50 letras, números, punto o guion bajo");
        }
        if (!p.correo().trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new ReglaNegocioException("El correo no es válido");
        }
        if (!ROLES.contains(p.rol())) {
            throw new ReglaNegocioException("Rol no válido");
        }
    }

    private void copiarDatos(UsuarioPeticion p, Usuario u) {
        Rol rol = rolRepositorio.findByNombre(p.rol())
                .orElseThrow(() -> new ReglaNegocioException("Rol no válido"));
        u.setRol(rol);
        u.setNombres(StringUtils.left(p.nombres().trim(), 80));
        u.setApellidos(StringUtils.left(p.apellidos().trim(), 100));
        u.setCorreo(p.correo().trim().toLowerCase());
    }

    private Usuario buscar(Long idUsuario) {
        return usuarioRepositorio.findById(idUsuario)
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado"));
    }

    /** Contraseña temporal de 8 caracteres: 5 letras y 3 números. */
    static String generarClave() {
        StringBuilder clave = new StringBuilder();
        for (int i = 0; i < 5; i++) clave.append(LETRAS.charAt(AZAR.nextInt(LETRAS.length())));
        for (int i = 0; i < 3; i++) clave.append(DIGITOS.charAt(AZAR.nextInt(DIGITOS.length())));
        return clave.toString();
    }

    private UsuarioDto aDto(Usuario u) {
        return new UsuarioDto(u.getIdUsuario(), u.getNombreUsuario(), u.getNombres(), u.getApellidos(),
                u.getCorreo(), u.getRol().getNombre(), Boolean.TRUE.equals(u.getActivo()),
                u.getIntentosFallidos() >= MAXIMO_INTENTOS, Boolean.TRUE.equals(u.getDebeCambiarClave()),
                u.getUltimoAcceso());
    }
}
