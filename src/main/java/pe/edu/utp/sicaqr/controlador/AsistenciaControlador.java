package pe.edu.utp.sicaqr.controlador;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.utp.sicaqr.dto.CorreccionPeticion;
import pe.edu.utp.sicaqr.dto.FilaAsistencia;
import pe.edu.utp.sicaqr.dto.RegistroDniPeticion;
import pe.edu.utp.sicaqr.dto.RegistroQrPeticion;
import pe.edu.utp.sicaqr.dto.ResultadoRegistro;
import pe.edu.utp.sicaqr.dto.VerificacionDniDto;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.seguridad.ControlAcceso;
import pe.edu.utp.sicaqr.servicio.ServicioAlertas;
import pe.edu.utp.sicaqr.servicio.ServicioAsistencia;
import pe.edu.utp.sicaqr.servicio.ServicioCierreDiario;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** API de registro de ingreso (V04) y consulta de asistencia (V05). */
@RestController
@RequestMapping("/api/asistencias")
public class AsistenciaControlador {

    private final ServicioAsistencia servicioAsistencia;
    private final ServicioCierreDiario servicioCierreDiario;
    private final ServicioAlertas servicioAlertas;

    public AsistenciaControlador(ServicioAsistencia servicioAsistencia,
                                 ServicioCierreDiario servicioCierreDiario,
                                 ServicioAlertas servicioAlertas) {
        this.servicioAsistencia = servicioAsistencia;
        this.servicioCierreDiario = servicioCierreDiario;
        this.servicioAlertas = servicioAlertas;
    }

    /**
     * POST /api/asistencias/qr   (RF-01, RF-02)
     * { "token": "7fc5e6a7-...", "capturadoEn": "2026-10-27T07:35:00", "uuidSincronizacion": "..." }
     */
    @PostMapping("/qr")
    public ResponseEntity<ResultadoRegistro> registrarPorQr(@RequestBody RegistroQrPeticion peticion,
                                                            HttpServletRequest request) {
        UsuarioSesion usuario = ControlAcceso.usuarioActual();
        ResultadoRegistro resultado = servicioAsistencia.registrarPorQr(peticion, usuario, request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(resultado);
    }

    /** GET /api/asistencias/dni/81234501: datos y foto para verificar antes de registrar (RF-10) */
    @GetMapping("/dni/{dni}")
    public VerificacionDniDto verificarDni(@PathVariable String dni) {
        return servicioAsistencia.verificarDni(dni);
    }

    /** POST /api/asistencias/dni  { "dni": "81234501" }   (RF-10) */
    @PostMapping("/dni")
    public ResponseEntity<ResultadoRegistro> registrarPorDni(@RequestBody RegistroDniPeticion peticion,
                                                             HttpServletRequest request) {
        UsuarioSesion usuario = ControlAcceso.usuarioActual();
        ResultadoRegistro resultado = servicioAsistencia.registrarPorDni(peticion, usuario, request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(resultado);
    }

    /** GET /api/asistencias?idSeccion=3&desde=2026-10-01&hasta=2026-10-31   (RF-04) */
    @GetMapping
    public List<FilaAsistencia> consultar(
            @RequestParam(required = false) Long idSeccion,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicioAsistencia.consultar(idSeccion, desde, hasta, ControlAcceso.usuarioActual());
    }

    /** GET /api/asistencias/historial?documento=81234501 (DNI o código): asistencia del año de un estudiante */
    @GetMapping("/historial")
    public List<FilaAsistencia> historial(@RequestParam String documento) {
        return servicioAsistencia.historial(documento, ControlAcceso.usuarioActual());
    }

    /** PUT /api/asistencias/15  { "estado": "PUNTUAL", "motivo": "Se escaneó a otro estudiante" } */
    @PutMapping("/{id}")
    public FilaAsistencia corregir(@PathVariable Long id, @RequestBody CorreccionPeticion peticion,
                                   HttpServletRequest request) {
        return servicioAsistencia.corregir(id, peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    /**
     * POST /api/asistencias/cierre?fecha=2026-10-27
     * Genera a mano las inasistencias del día, por ejemplo si el servidor estuvo apagado a la
     * hora de corte. Solo crea las que faltan; sin fecha, cierra el día de hoy.
     */
    @PostMapping("/cierre")
    public Map<String, Object> cerrarDia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        UsuarioSesion usuario = ControlAcceso.usuarioActual();
        LocalDate dia = fecha != null ? fecha : LocalDate.now();
        int creadas = servicioCierreDiario.generarInasistencias(dia, LocalDateTime.now(), usuario.idUsuario());
        servicioAlertas.evaluarMes(dia);
        return Map.of("fecha", dia.toString(), "inasistenciasCreadas", creadas);
    }
}
