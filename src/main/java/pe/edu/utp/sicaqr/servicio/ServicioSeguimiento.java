package pe.edu.utp.sicaqr.servicio;

import pe.edu.utp.sicaqr.dto.AlertaDto;
import pe.edu.utp.sicaqr.dto.DocumentoAdjunto;
import pe.edu.utp.sicaqr.dto.EnvioPeticion;
import pe.edu.utp.sicaqr.dto.JustificacionDto;
import pe.edu.utp.sicaqr.dto.JustificacionPeticion;
import pe.edu.utp.sicaqr.dto.EstadoEnvioDto;
import pe.edu.utp.sicaqr.dto.NotificacionDto;
import pe.edu.utp.sicaqr.dto.PorJustificarDto;
import pe.edu.utp.sicaqr.dto.RevisionPeticion;
import pe.edu.utp.sicaqr.dto.SeguimientoPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;

import java.time.LocalDate;
import java.util.List;

/**
 * Justificaciones, alertas y avisos al apoderado (V06, V07, V08).
 * El docente ve solo los de sus secciones.
 */
public interface ServicioSeguimiento {

    List<JustificacionDto> listarJustificaciones(UsuarioSesion usuario);

    /** Tardanzas e inasistencias sin justificar que todavía están dentro del plazo. */
    List<PorJustificarDto> listarPorJustificar(UsuarioSesion usuario);

    /**
     * Registra la justificación con su documento de sustento (RF-05, CU-05).
     * Si la registra el auxiliar, queda PENDIENTE hasta que la dirección o el tutor la revisen;
     * si la registra la dirección o el administrador, queda aprobada en el mismo acto.
     */
    JustificacionDto registrarJustificacion(JustificacionPeticion peticion, byte[] documento,
                                            UsuarioSesion usuario, String ip);

    /**
     * Aprueba o rechaza una justificación pendiente (RF-06, CU-06): la dirección, el administrador
     * o el tutor de la sección. Al aprobarla, la falta deja de contar para las alertas.
     */
    JustificacionDto revisarJustificacion(Long idJustificacion, RevisionPeticion peticion,
                                          UsuarioSesion usuario, String ip);

    /** Documento de sustento de la justificación; el docente solo ve los de sus secciones. */
    DocumentoAdjunto documentoJustificacion(Long idJustificacion, UsuarioSesion usuario);

    List<AlertaDto> listarAlertas(UsuarioSesion usuario);

    /** Seguimiento de una alerta por el tutor o la dirección (RF-09). */
    AlertaDto atenderAlerta(Long idAlerta, SeguimientoPeticion peticion, UsuarioSesion usuario, String ip);

    List<NotificacionDto> listarNotificaciones(String estado);

    /** Marca el aviso como enviado o fallido después de enviarlo por WhatsApp (RF-06). */
    NotificacionDto registrarEnvio(Long idNotificacion, EnvioPeticion peticion, UsuarioSesion usuario, String ip);

    /** Descarta (anula) los avisos pendientes y fallidos creados entre dos fechas; devuelve cuántos. */
    int descartarAvisos(LocalDate desde, LocalDate hasta, UsuarioSesion usuario, String ip);

    /** Modo de envío de los avisos: automático por la Cloud API de Meta o manual. */
    EstadoEnvioDto estadoEnvio();
}
