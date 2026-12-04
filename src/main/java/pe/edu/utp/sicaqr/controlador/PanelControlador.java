package pe.edu.utp.sicaqr.controlador;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import pe.edu.utp.sicaqr.dto.PuntoTendencia;
import pe.edu.utp.sicaqr.dto.ResumenDia;
import pe.edu.utp.sicaqr.dto.SeccionDia;
import pe.edu.utp.sicaqr.dto.SeccionDto;
import pe.edu.utp.sicaqr.seguridad.ControlAcceso;
import pe.edu.utp.sicaqr.servicio.ServicioAsistencia;
import pe.edu.utp.sicaqr.servicio.ServicioPanel;

import java.time.LocalDate;
import java.util.List;

/**
 * API de indicadores y gráficos del panel principal (V02) y catálogo de secciones.
 * Todos los roles; el docente recibe solo los datos de sus secciones.
 */
@RestController
@RequestMapping("/api")
public class PanelControlador {

    private final ServicioAsistencia servicioAsistencia;
    private final ServicioPanel servicioPanel;

    public PanelControlador(ServicioAsistencia servicioAsistencia, ServicioPanel servicioPanel) {
        this.servicioAsistencia = servicioAsistencia;
        this.servicioPanel = servicioPanel;
    }

    /** GET /api/panel/resumen?fecha=2026-10-23 */
    @GetMapping("/panel/resumen")
    public ResumenDia resumen(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return servicioPanel.resumen(fecha, ControlAcceso.usuarioActual());
    }

    /** GET /api/panel/tendencia?dias=30 */
    @GetMapping("/panel/tendencia")
    public List<PuntoTendencia> tendencia(@RequestParam(defaultValue = "30") int dias) {
        return servicioPanel.tendencia(dias, ControlAcceso.usuarioActual());
    }

    /** GET /api/panel/secciones?fecha=2026-10-23 */
    @GetMapping("/panel/secciones")
    public List<SeccionDia> porSeccion(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return servicioPanel.porSeccion(fecha, ControlAcceso.usuarioActual());
    }

    /** GET /api/secciones */
    @GetMapping("/secciones")
    public List<SeccionDto> secciones() {
        return servicioAsistencia.listarSecciones(ControlAcceso.usuarioActual());
    }
}
