package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.AlertaDto;
import pe.edu.utp.sicaqr.dto.EnvioPeticion;
import pe.edu.utp.sicaqr.dto.JustificacionDto;
import pe.edu.utp.sicaqr.dto.JustificacionPeticion;
import pe.edu.utp.sicaqr.dto.NotificacionDto;
import pe.edu.utp.sicaqr.dto.SeguimientoPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;

import java.util.List;

/**
 * Justificaciones, alertas y avisos al apoderado (V06, V07, V08).
 * El docente ve solo los de sus secciones.
 */
public interface ServicioSeguimiento {

    List<JustificacionDto> listarJustificaciones(UsuarioSesion usuario);

    /**
     * Registra una justificación ya aprobada por dirección (RF-05). La tardanza o inasistencia
     * deja de contar para las alertas.
     */
    JustificacionDto registrarJustificacion(JustificacionPeticion peticion, UsuarioSesion administrador, String ip);

    List<AlertaDto> listarAlertas(UsuarioSesion usuario);

    /** Seguimiento de una alerta por el tutor o la dirección (RF-09). */
    AlertaDto atenderAlerta(Long idAlerta, SeguimientoPeticion peticion, UsuarioSesion usuario, String ip);

    List<NotificacionDto> listarNotificaciones(String estado);

    /** Marca el aviso como enviado o fallido después de enviarlo por WhatsApp (RF-06). */
    NotificacionDto registrarEnvio(Long idNotificacion, EnvioPeticion peticion, UsuarioSesion usuario, String ip);
}
