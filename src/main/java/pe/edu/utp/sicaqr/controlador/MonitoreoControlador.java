package pe.edu.utp.sicaqr.controlador;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.sicaqr.dto.EstadoMonitoreoDto;
import pe.edu.utp.sicaqr.dto.ResultadoMantenimientoDto;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.monitoreo.ServicioMantenimiento;
import pe.edu.utp.sicaqr.monitoreo.ServicioMonitoreo;
import pe.edu.utp.sicaqr.seguridad.ControlAcceso;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * V15 · Monitoreo y mantenimiento del sistema: indicadores (KPI), historial por minuto, prueba de logs
 * y mantenimiento preventivo. Consulta: ADMINISTRADOR y DIRECCION. Lo demás: solo ADMINISTRADOR.
 */
@RestController
@RequestMapping("/api/admin/monitoreo")
public class MonitoreoControlador {

    private final ServicioMonitoreo servicioMonitoreo;
    private final ServicioMantenimiento servicioMantenimiento;

    public MonitoreoControlador(ServicioMonitoreo servicioMonitoreo, ServicioMantenimiento servicioMantenimiento) {
        this.servicioMonitoreo = servicioMonitoreo;
        this.servicioMantenimiento = servicioMantenimiento;
    }

    /** GET /api/admin/monitoreo */
    @GetMapping
    public EstadoMonitoreoDto estado() {
        return servicioMonitoreo.estado(LocalDateTime.now());
    }

    /** POST /api/admin/monitoreo/prueba-log?nivel=ERROR */
    @PostMapping("/prueba-log")
    public Map<String, String> pruebaLog(@RequestParam String nivel) {
        UsuarioSesion usuario = ControlAcceso.usuarioActual();
        return Map.of("mensaje", servicioMonitoreo.generarLogPrueba(nivel, usuario.nombreUsuario()));
    }

    /** GET /api/admin/monitoreo/mantenimiento: última ejecución (204 si aún no hubo ninguna) */
    @GetMapping("/mantenimiento")
    public ResponseEntity<ResultadoMantenimientoDto> ultimoMantenimiento() {
        ResultadoMantenimientoDto ultimo = servicioMantenimiento.ultimo();
        return ultimo == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(ultimo);
    }

    /** POST /api/admin/monitoreo/mantenimiento: ejecutar el mantenimiento ahora */
    @PostMapping("/mantenimiento")
    public ResultadoMantenimientoDto ejecutarMantenimiento(HttpServletRequest request) {
        UsuarioSesion usuario = ControlAcceso.usuarioActual();
        return servicioMantenimiento.ejecutar(LocalDateTime.now(), usuario.idUsuario(), request.getRemoteAddr());
    }
}
