package pe.edu.utp.sicaqr.controlador;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.edu.utp.sicaqr.dto.AlertaDto;
import pe.edu.utp.sicaqr.dto.DocumentoAdjunto;
import pe.edu.utp.sicaqr.dto.EnvioPeticion;
import pe.edu.utp.sicaqr.dto.DescartePeticion;
import pe.edu.utp.sicaqr.dto.EstadoEnvioDto;
import pe.edu.utp.sicaqr.dto.JustificacionDto;
import pe.edu.utp.sicaqr.dto.JustificacionPeticion;
import pe.edu.utp.sicaqr.dto.NotificacionDto;
import pe.edu.utp.sicaqr.dto.PorJustificarDto;
import pe.edu.utp.sicaqr.dto.RevisionPeticion;
import pe.edu.utp.sicaqr.dto.SeguimientoPeticion;
import pe.edu.utp.sicaqr.seguridad.ControlAcceso;
import pe.edu.utp.sicaqr.servicio.ServicioSeguimiento;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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

    /** GET /api/justificaciones/por-justificar: tardanzas e inasistencias sin justificar dentro del plazo */
    @GetMapping("/justificaciones/por-justificar")
    public List<PorJustificarDto> porJustificar() {
        return servicioSeguimiento.listarPorJustificar(ControlAcceso.usuarioActual());
    }

    /**
     * POST /api/justificaciones   (RF-05, CU-05)
     * Formulario multipart: dni, fecha, motivo, observacion y el archivo "documento" (foto o PDF).
     * La del auxiliar queda pendiente; la de la dirección o el administrador, aprobada.
     */
    @PostMapping(value = "/justificaciones", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JustificacionDto> registrarJustificacion(
            @RequestParam String dni,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam String motivo,
            @RequestParam(required = false) String observacion,
            @RequestParam(required = false) MultipartFile documento,
            HttpServletRequest request) throws IOException {
        JustificacionDto creada = servicioSeguimiento.registrarJustificacion(
                new JustificacionPeticion(dni, fecha, motivo, observacion),
                documento == null ? null : documento.getBytes(),
                ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    /** PUT /api/justificaciones/4/revision  { "aprobar": false, "comentario": "..." }   (RF-06, CU-06) */
    @PutMapping("/justificaciones/{id}/revision")
    public JustificacionDto revisarJustificacion(@PathVariable Long id, @RequestBody RevisionPeticion peticion,
                                                 HttpServletRequest request) {
        return servicioSeguimiento.revisarJustificacion(id, peticion, ControlAcceso.usuarioActual(),
                request.getRemoteAddr());
    }

    /** GET /api/justificaciones/4/documento: foto o PDF del sustento */
    @GetMapping("/justificaciones/{id}/documento")
    public ResponseEntity<byte[]> documento(@PathVariable Long id) {
        DocumentoAdjunto documento = servicioSeguimiento.documentoJustificacion(id, ControlAcceso.usuarioActual());
        if (documento == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(documento.tipo()))
                .cacheControl(CacheControl.noStore())
                .body(documento.contenido());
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

    /** GET /api/notificaciones/envio  → modo automático o manual (RF-09) */
    @GetMapping("/notificaciones/envio")
    public EstadoEnvioDto estadoEnvio() {
        return servicioSeguimiento.estadoEnvio();
    }

    /** PUT /api/notificaciones/descartar  { "desde": "2026-12-03", "hasta": "2026-12-03" }  (V06) */
    @PutMapping("/notificaciones/descartar")
    public Map<String, Integer> descartarAvisos(@RequestBody DescartePeticion peticion, HttpServletRequest request) {
        int descartados = servicioSeguimiento.descartarAvisos(peticion.desde(), peticion.hasta(),
                ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return Map.of("descartados", descartados);
    }

    /** PUT /api/notificaciones/8/envio  { "enviado": true }   (RF-06) */
    @PutMapping("/notificaciones/{id}/envio")
    public NotificacionDto registrarEnvio(@PathVariable Long id, @RequestBody EnvioPeticion peticion,
                                          HttpServletRequest request) {
        return servicioSeguimiento.registrarEnvio(id, peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }
}
