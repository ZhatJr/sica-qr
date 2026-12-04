package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.ClaveTemporal;
import pe.edu.utp.sicaqr.dto.UsuarioDto;
import pe.edu.utp.sicaqr.dto.UsuarioPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;

import java.util.List;

/** Administración de las cuentas del personal (V09). */
public interface ServicioUsuarios {

    List<UsuarioDto> listar();

    /** Docentes activos, para asignarles secciones. */
    List<UsuarioDto> listarDocentes();

    /** Crea la cuenta con una contraseña temporal que el usuario cambia al ingresar. */
    ClaveTemporal crear(UsuarioPeticion peticion, UsuarioSesion administrador, String ip);

    UsuarioDto actualizar(Long idUsuario, UsuarioPeticion peticion, UsuarioSesion administrador, String ip);

    /** Activa o desactiva la cuenta. Las cuentas no se eliminan, para conservar el historial. */
    UsuarioDto cambiarEstado(Long idUsuario, boolean activo, UsuarioSesion administrador, String ip);

    /** Genera una contraseña temporal y desbloquea la cuenta. */
    ClaveTemporal restablecerClave(Long idUsuario, UsuarioSesion administrador, String ip);
}
