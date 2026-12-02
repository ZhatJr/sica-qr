package pe.edu.utp.sicaqr.controlador;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.utp.sicaqr.dto.AlertaDto;
import pe.edu.utp.sicaqr.dto.EnvioPeticion;
import pe.edu.utp.sicaqr.dto.JustificacionDto;
import pe.edu.utp.sicaqr.dto.JustificacionPeticion;
import pe.edu.utp.sicaqr.dto.NotificacionDto;
import pe.edu.utp.sicaqr.dto.SeguimientoPeticion;
import pe.edu.utp.sicaqr.seguridad.ControlAcceso;
import pe.edu.utp.sicaqr.servicio.ServicioSeguimiento;

import java.util.List;

/** API de justificaciones (V07), alertas (V08) y avisos al apoderado (V06). */
@RestController
@RequestMapping("/api")
public class SeguimientoControlador {

    private final ServicioSeguimiento servicioSeguimiento;

    public SeguimientoControlador(ServicioSeguimiento servicioSeguimiento) {
        this.servicioSeguimiento = servicioSeguimiento;
    }

    /** GET /api/justificaciones   (V07) */
    @GetMapping("/justificaciones")
    public List<JustificacionDto> justificaciones() {
        return servicioSeguimiento.listarJustificaciones(ControlAcceso.usuarioActual());
    }

    /** POST /api/justificaciones  { "dni": "81234501", "fecha": "2026-11-20", "motivo": "Salud" }   (RF-05) */
    @PostMapping("/justificaciones")
    public ResponseEntity<JustificacionDto> registrarJustificacion(@RequestBody JustificacionPeticion peticion,
                                                                   HttpServletRequest request) {
        JustificacionDto creada = servicioSeguimiento.registrarJustificacion(peticion,
                ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    /** GET /api/alertas   (V08) */
    @GetMapping("/alertas")
    public List<AlertaDto> alertas() {
        return servicioSeguimiento.listarAlertas(ControlAcceso.usuarioActual());
    }

    /** PUT /api/alertas/5/seguimiento  { "estado": "ATENDIDA", "observacion": "..." }   (RF-09) */
    @PutMapping("/alertas/{id}/seguimiento")
    public AlertaDto atenderAlerta(@PathVariable Long id, @RequestBody SeguimientoPeticion peticion,
                                   HttpServletRequest request) {
        return servicioSeguimiento.atenderAlerta(id, peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    /** GET /api/notificaciones?estado=PENDIENTE   (V06) */
    @GetMapping("/notificaciones")
    public List<NotificacionDto> notificaciones(@RequestParam(required = false) String estado) {
        return servicioSeguimiento.listarNotificaciones(estado);
    }

    /** PUT /api/notificaciones/8/envio  { "enviado": true }   (RF-06) */
    @PutMapping("/notificaciones/{id}/envio")
    public NotificacionDto registrarEnvio(@PathVariable Long id, @RequestBody EnvioPeticion peticion,
                                          HttpServletRequest request) {
        return servicioSeguimiento.registrarEnvio(id, peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }
}
