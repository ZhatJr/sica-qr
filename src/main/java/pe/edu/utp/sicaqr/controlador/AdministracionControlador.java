package pe.edu.utp.sicaqr.controlador;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.edu.utp.sicaqr.dto.AsignacionDto;
import pe.edu.utp.sicaqr.dto.AsignacionPeticion;
import pe.edu.utp.sicaqr.dto.AuditoriaDto;
import pe.edu.utp.sicaqr.dto.ClaveTemporal;
import pe.edu.utp.sicaqr.dto.ConfiguracionDto;
import pe.edu.utp.sicaqr.dto.DiaCalendarioDto;
import pe.edu.utp.sicaqr.dto.EstudianteAdminDto;
import pe.edu.utp.sicaqr.dto.EstudiantePeticion;
import pe.edu.utp.sicaqr.dto.PeriodoDto;
import pe.edu.utp.sicaqr.dto.PeriodoPeticion;
import pe.edu.utp.sicaqr.dto.PromocionEstudianteDto;
import pe.edu.utp.sicaqr.dto.PromocionPeticion;
import pe.edu.utp.sicaqr.dto.RetiroPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioDto;
import pe.edu.utp.sicaqr.dto.UsuarioPeticion;
import pe.edu.utp.sicaqr.seguridad.ControlAcceso;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;
import pe.edu.utp.sicaqr.servicio.ServicioAnioEscolar;
import pe.edu.utp.sicaqr.servicio.ServicioEstudiantes;
import pe.edu.utp.sicaqr.servicio.ServicioInstitucional;
import pe.edu.utp.sicaqr.servicio.ServicioUsuarios;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * API del módulo de administración: usuarios (V09), estudiantes (V10), secciones y tutores (V11),
 * configuración y calendario (V12), auditoría (V13) y año escolar (V14). Acceso: ADMINISTRADOR; la auditoría
 * también la consulta la dirección.
 */
@RestController
@RequestMapping("/api/admin")
public class AdministracionControlador {

    private final ServicioUsuarios servicioUsuarios;
    private final ServicioEstudiantes servicioEstudiantes;
    private final ServicioInstitucional servicioInstitucional;
    private final ServicioAnioEscolar servicioAnioEscolar;

    public AdministracionControlador(ServicioUsuarios servicioUsuarios,
                                     ServicioEstudiantes servicioEstudiantes,
                                     ServicioInstitucional servicioInstitucional,
                                     ServicioAnioEscolar servicioAnioEscolar) {
        this.servicioUsuarios = servicioUsuarios;
        this.servicioEstudiantes = servicioEstudiantes;
        this.servicioInstitucional = servicioInstitucional;
        this.servicioAnioEscolar = servicioAnioEscolar;
    }

    // ---------- Usuarios (V09) ----------

    @GetMapping("/usuarios")
    public List<UsuarioDto> usuarios() {
        return servicioUsuarios.listar();
    }

    @GetMapping("/docentes")
    public List<UsuarioDto> docentes() {
        return servicioUsuarios.listarDocentes();
    }

    @PostMapping("/usuarios")
    public ResponseEntity<ClaveTemporal> crearUsuario(@RequestBody UsuarioPeticion peticion, HttpServletRequest request) {
        ClaveTemporal clave = servicioUsuarios.crear(peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(clave);
    }

    @PutMapping("/usuarios/{id}")
    public UsuarioDto actualizarUsuario(@PathVariable Long id, @RequestBody UsuarioPeticion peticion,
                                        HttpServletRequest request) {
        return servicioUsuarios.actualizar(id, peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    /** PUT /api/admin/usuarios/5/estado?activo=false */
    @PutMapping("/usuarios/{id}/estado")
    public UsuarioDto cambiarEstado(@PathVariable Long id, @RequestParam boolean activo, HttpServletRequest request) {
        return servicioUsuarios.cambiarEstado(id, activo, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    @PutMapping("/usuarios/{id}/clave")
    public ClaveTemporal restablecerClave(@PathVariable Long id, HttpServletRequest request) {
        return servicioUsuarios.restablecerClave(id, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    // ---------- Estudiantes (V10) ----------

    @GetMapping("/estudiantes")
    public List<EstudianteAdminDto> estudiantes(@RequestParam(required = false) Long idSeccion) {
        return servicioEstudiantes.listar(idSeccion);
    }

    @PostMapping("/estudiantes")
    public ResponseEntity<EstudianteAdminDto> registrarEstudiante(@RequestBody EstudiantePeticion peticion,
                                                                  HttpServletRequest request) {
        EstudianteAdminDto creado = servicioEstudiantes.registrar(peticion, ControlAcceso.usuarioActual(),
                request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @PutMapping("/estudiantes/{id}")
    public EstudianteAdminDto actualizarEstudiante(@PathVariable Long id, @RequestBody EstudiantePeticion peticion,
                                                   HttpServletRequest request) {
        return servicioEstudiantes.actualizar(id, peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    @PutMapping("/estudiantes/{id}/retiro")
    public EstudianteAdminDto retirarEstudiante(@PathVariable Long id, @RequestBody RetiroPeticion peticion,
                                                HttpServletRequest request) {
        return servicioEstudiantes.retirar(id, peticion, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    /** POST /api/admin/estudiantes/4/foto  (multipart, campo "foto") */
    @PostMapping("/estudiantes/{id}/foto")
    public ResponseEntity<Void> subirFoto(@PathVariable Long id, @RequestParam("foto") MultipartFile foto,
                                          HttpServletRequest request) throws IOException {
        servicioEstudiantes.guardarFoto(id, foto.getBytes(), foto.getContentType(), ControlAcceso.usuarioActual(),
                request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /** DELETE /api/admin/estudiantes/4/foto */
    @DeleteMapping("/estudiantes/{id}/foto")
    public ResponseEntity<Void> eliminarFoto(@PathVariable Long id, HttpServletRequest request) {
        servicioEstudiantes.eliminarFoto(id, ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    // ---------- Secciones y tutores (V11) ----------

    @GetMapping("/asignaciones")
    public List<AsignacionDto> asignaciones() {
        return servicioInstitucional.listarAsignaciones();
    }

    @PostMapping("/asignaciones")
    public ResponseEntity<AsignacionDto> asignar(@RequestBody AsignacionPeticion peticion, HttpServletRequest request) {
        AsignacionDto creada = servicioInstitucional.asignar(peticion, ControlAcceso.usuarioActual(),
                request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @PutMapping("/asignaciones/{id}/quitar")
    public ResponseEntity<Void> quitarAsignacion(@PathVariable Long id, HttpServletRequest request) {
        servicioInstitucional.quitarAsignacion(id, ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    // ---------- Configuración y calendario (V12) ----------

    @GetMapping("/configuracion")
    public List<ConfiguracionDto> configuracion() {
        return servicioInstitucional.listarConfiguracion();
    }

    @PutMapping("/configuracion")
    public ConfiguracionDto guardarConfiguracion(@RequestBody ConfiguracionDto datos, HttpServletRequest request) {
        return servicioInstitucional.guardarConfiguracion(datos, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    /** PUT /api/admin/configuracion/PRIMARIA/quitar: el nivel vuelve a la configuración general */
    @PutMapping("/configuracion/{nivel}/quitar")
    public ResponseEntity<Void> quitarConfiguracionNivel(@PathVariable String nivel, HttpServletRequest request) {
        servicioInstitucional.quitarConfiguracionNivel(nivel, ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /** GET /api/admin/calendario?anio=2026&mes=11 */
    @GetMapping("/calendario")
    public List<DiaCalendarioDto> calendario(@RequestParam int anio, @RequestParam int mes) {
        return servicioInstitucional.calendario(anio, mes);
    }

    /** PUT /api/admin/calendario/2026-11-27  { "esLaborable": false, "descripcion": "Suspensión por lluvias" } */
    @PutMapping("/calendario/{fecha}")
    public DiaCalendarioDto guardarDia(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                       @RequestBody DiaCalendarioDto dia, HttpServletRequest request) {
        return servicioInstitucional.guardarDia(fecha, dia.esLaborable(), dia.descripcion(),
                ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    // ---------- Año escolar (V14) ----------

    @GetMapping("/periodos")
    public List<PeriodoDto> periodos() {
        return servicioAnioEscolar.listar();
    }

    @PostMapping("/periodos")
    public ResponseEntity<PeriodoDto> crearPeriodo(@RequestBody PeriodoPeticion peticion, HttpServletRequest request) {
        if (peticion == null || peticion.anio() == null) {
            throw new ReglaNegocioException("Indique el año, la fecha de inicio y la de fin");
        }
        PeriodoDto creado = servicioAnioEscolar.crear(peticion.anio(), peticion.fechaInicio(), peticion.fechaFin(),
                ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    /** GET /api/admin/periodos/2/promocion?idSeccionOrigen=8 */
    @GetMapping("/periodos/{id}/promocion")
    public List<PromocionEstudianteDto> estudiantesParaPromover(@PathVariable Long id,
                                                                @RequestParam Long idSeccionOrigen) {
        return servicioAnioEscolar.estudiantesParaPromover(id, idSeccionOrigen);
    }

    @PostMapping("/periodos/{id}/promocion")
    public Map<String, Integer> promover(@PathVariable Long id, @RequestBody PromocionPeticion peticion,
                                         HttpServletRequest request) {
        int cantidad = servicioAnioEscolar.promover(id, peticion, ControlAcceso.usuarioActual(),
                request.getRemoteAddr());
        return Map.of("matriculados", cantidad);
    }

    @PutMapping("/periodos/{id}/activar")
    public PeriodoDto activarPeriodo(@PathVariable Long id, HttpServletRequest request) {
        return servicioAnioEscolar.activar(id, ControlAcceso.usuarioActual(), request.getRemoteAddr());
    }

    /** PUT /api/admin/periodos/2/cancelar: descarta el año en planificación */
    @PutMapping("/periodos/{id}/cancelar")
    public ResponseEntity<Void> cancelarPeriodo(@PathVariable Long id, HttpServletRequest request) {
        servicioAnioEscolar.cancelar(id, ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /** PUT /api/admin/periodos/2/promocion/15/quitar: quita la matrícula del año nuevo */
    @PutMapping("/periodos/{id}/promocion/{idEstudiante}/quitar")
    public ResponseEntity<Void> quitarMatricula(@PathVariable Long id, @PathVariable Long idEstudiante,
                                                HttpServletRequest request) {
        servicioAnioEscolar.quitarMatricula(id, idEstudiante, ControlAcceso.usuarioActual(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    // ---------- Auditoría (V13) ----------

    /** GET /api/admin/auditoria?desde=2026-11-01&hasta=2026-11-30 */
    @GetMapping("/auditoria")
    public List<AuditoriaDto> auditoria(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicioInstitucional.auditoria(desde, hasta);
    }
}
