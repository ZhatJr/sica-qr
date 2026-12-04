package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.AsignacionDto;
import pe.edu.utp.sicaqr.dto.AsignacionPeticion;
import pe.edu.utp.sicaqr.dto.AuditoriaDto;
import pe.edu.utp.sicaqr.dto.ConfiguracionDto;
import pe.edu.utp.sicaqr.dto.DiaCalendarioDto;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.modelo.AsignacionDocente;
import pe.edu.utp.sicaqr.modelo.CalendarioEscolar;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.modelo.Seccion;
import pe.edu.utp.sicaqr.modelo.Usuario;
import pe.edu.utp.sicaqr.repositorio.AsignacionDocenteRepositorio;
import pe.edu.utp.sicaqr.repositorio.AuditoriaRepositorio;
import pe.edu.utp.sicaqr.repositorio.CalendarioEscolarRepositorio;
import pe.edu.utp.sicaqr.repositorio.ConfiguracionRepositorio;
import pe.edu.utp.sicaqr.repositorio.JustificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;
import pe.edu.utp.sicaqr.repositorio.SeccionRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;
import pe.edu.utp.sicaqr.seguridad.Roles;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Implementación de la administración institucional. */
@Service
public class ServicioInstitucionalImpl implements ServicioInstitucional {

    private static final Set<String> NIVELES = Set.of("INICIAL", "PRIMARIA", "SECUNDARIA");
    private static final Set<String> TIPOS_ASIGNACION = Set.of("TUTOR", "DOCENTE");

    private final AsignacionDocenteRepositorio asignacionRepositorio;
    private final ConfiguracionRepositorio configuracionRepositorio;
    private final CalendarioEscolarRepositorio calendarioRepositorio;
    private final RegistroAsistenciaRepositorio registroRepositorio;
    private final NotificacionRepositorio notificacionRepositorio;
    private final JustificacionRepositorio justificacionRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final SeccionRepositorio seccionRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final AuditoriaRepositorio auditoriaRepositorio;
    private final ServicioAuditoria auditoria;

    public ServicioInstitucionalImpl(AsignacionDocenteRepositorio asignacionRepositorio,
                                     ConfiguracionRepositorio configuracionRepositorio,
                                     CalendarioEscolarRepositorio calendarioRepositorio,
                                     RegistroAsistenciaRepositorio registroRepositorio,
                                     NotificacionRepositorio notificacionRepositorio,
                                     JustificacionRepositorio justificacionRepositorio,
                                     PeriodoAcademicoRepositorio periodoRepositorio,
                                     SeccionRepositorio seccionRepositorio,
                                     UsuarioRepositorio usuarioRepositorio,
                                     AuditoriaRepositorio auditoriaRepositorio,
                                     ServicioAuditoria auditoria) {
        this.asignacionRepositorio = asignacionRepositorio;
        this.configuracionRepositorio = configuracionRepositorio;
        this.calendarioRepositorio = calendarioRepositorio;
        this.registroRepositorio = registroRepositorio;
        this.notificacionRepositorio = notificacionRepositorio;
        this.justificacionRepositorio = justificacionRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.seccionRepositorio = seccionRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.auditoriaRepositorio = auditoriaRepositorio;
        this.auditoria = auditoria;
    }

    // =====================================================
    // SECCIONES Y TUTORES
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<AsignacionDto> listarAsignaciones() {
        return asignacionRepositorio.findByPeriodoAndActivoTrue(periodoActivo()).stream()
                .sorted(Comparator.comparing((AsignacionDocente a) -> a.getSeccion().getIdSeccion())
                        .thenComparing(a -> a.getTipo()))
                .map(this::aDto)
                .toList();
    }

    @Override
    @Transactional
    public AsignacionDto asignar(AsignacionPeticion p, UsuarioSesion administrador, String ip) {
        if (p == null || p.idUsuario() == null || p.idSeccion() == null || !TIPOS_ASIGNACION.contains(p.tipo())) {
            throw new ReglaNegocioException("Seleccione el docente, la sección y si es tutor o docente de aula");
        }
        PeriodoAcademico periodo = periodoActivo();
        Usuario docente = usuarioRepositorio.findById(p.idUsuario())
                .filter(u -> Roles.DOCENTE.equals(u.getRol().getNombre()) && Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new ReglaNegocioException("Seleccione un docente activo"));
        Seccion seccion = seccionRepositorio.findById(p.idSeccion())
                .orElseThrow(() -> new ReglaNegocioException("La sección no existe"));

        if ("TUTOR".equals(p.tipo())) {
            asignacionRepositorio.findBySeccionAndPeriodoAndTipoAndActivoTrue(seccion, periodo, "TUTOR")
                    .filter(a -> !a.getUsuario().getIdUsuario().equals(docente.getIdUsuario()))
                    .ifPresent(a -> {
                        throw new ReglaNegocioException("La sección " + Formato.seccion(seccion)
                                + " ya tiene como tutor a " + Formato.nombre(a.getUsuario()) + ". Quítelo primero.");
                    });
        }

        // Si existía una asignación anterior del mismo docente y sección, se reactiva
        AsignacionDocente asignacion = asignacionRepositorio
                .findByUsuarioAndSeccionAndPeriodo(docente, seccion, periodo)
                .orElseGet(AsignacionDocente::new);
        if (Boolean.TRUE.equals(asignacion.getActivo()) && asignacion.getIdAsignacion() != null
                && asignacion.getTipo().equals(p.tipo())) {
            throw new ReglaNegocioException("La asignación ya existe");
        }
        asignacion.setUsuario(docente);
        asignacion.setSeccion(seccion);
        asignacion.setPeriodo(periodo);
        asignacion.setTipo(p.tipo());
        asignacion.setActivo(true);
        asignacion.setAsignadoEn(LocalDateTime.now());
        asignacionRepositorio.save(asignacion);

        auditoria.registrar(administrador.idUsuario(), "INSERT", "asignacion_docente", asignacion.getIdAsignacion(),
                Map.of("docente", docente.getNombreUsuario(), "seccion", Formato.seccion(seccion), "tipo", p.tipo()), ip);
        return aDto(asignacion);
    }

    @Override
    @Transactional
    public void quitarAsignacion(Long idAsignacion, UsuarioSesion administrador, String ip) {
        AsignacionDocente asignacion = asignacionRepositorio.findById(idAsignacion)
                .orElseThrow(() -> new ReglaNegocioException("La asignación no existe"));
        asignacion.setActivo(false);
        asignacionRepositorio.save(asignacion);
        auditoria.registrar(administrador.idUsuario(), "UPDATE", "asignacion_docente", idAsignacion,
                Map.of("activo", false), ip);
    }

    // =====================================================
    // CONFIGURACIÓN DEL HORARIO
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<ConfiguracionDto> listarConfiguracion() {
        return configuracionRepositorio.findByPeriodoAndActivoTrue(periodoActivo()).stream()
                .sorted(Comparator.comparing(c -> c.getNivelEducativo() == null ? "" : c.getNivelEducativo()))
                .map(this::aDto)
                .toList();
    }

    @Override
    @Transactional
    public ConfiguracionDto guardarConfiguracion(ConfiguracionDto d, UsuarioSesion administrador, String ip) {
        validarConfiguracion(d);
        PeriodoAcademico periodo = periodoActivo();
        String nivel = StringUtils.trimToNull(d.nivelEducativo());

        Optional<Configuracion> existente = configuracionRepositorio.findByPeriodoAndActivoTrue(periodo).stream()
                .filter(c -> nivel == null ? c.getNivelEducativo() == null : nivel.equals(c.getNivelEducativo()))
                .findFirst();

        Configuracion c = existente.orElseGet(() -> {
            Configuracion nueva = new Configuracion();
            nueva.setPeriodo(periodo);
            nueva.setNivelEducativo(nivel);
            nueva.setVigenteDesde(LocalDate.now());
            nueva.setActivo(true);
            nueva.setUsuarioCreador(usuarioRepositorio.getReferenceById(administrador.idUsuario()));
            return nueva;
        });
        String anterior = existente.map(x -> x.getHoraEntrada() + " / " + x.getToleranciaMinutos() + " min / "
                + x.getHoraCorte()).orElse("nueva");

        c.setHoraEntrada(d.horaEntrada());
        c.setToleranciaMinutos(d.toleranciaMinutos());
        c.setHoraCorte(d.horaCorte());
        c.setPlazoJustificacionDias(d.plazoJustificacionDias());
        c.setUmbralTardanzas(d.umbralTardanzas());
        c.setUmbralInasistencias(d.umbralInasistencias());
        c.setDesfaseRelojMinutos(d.desfaseRelojMinutos());
        configuracionRepositorio.save(c);

        auditoria.registrar(administrador.idUsuario(), existente.isPresent() ? "UPDATE" : "INSERT", "configuracion",
                c.getIdConfiguracion(),
                Map.of("nivel", nivel == null ? "TODOS" : nivel, "anterior", anterior,
                        "nuevo", c.getHoraEntrada() + " / " + c.getToleranciaMinutos() + " min / " + c.getHoraCorte()),
                ip);
        return aDto(c);
    }

    @Override
    @Transactional
    public void quitarConfiguracionNivel(String nivelEducativo, UsuarioSesion administrador, String ip) {
        if (!NIVELES.contains(nivelEducativo)) {
            throw new ReglaNegocioException("Nivel no válido");
        }
        configuracionRepositorio.findByPeriodoAndActivoTrue(periodoActivo()).stream()
                .filter(c -> nivelEducativo.equals(c.getNivelEducativo()))
                .findFirst()
                .ifPresent(c -> {
                    c.setActivo(false);
                    c.setVigenteHasta(LocalDate.now());
                    configuracionRepositorio.save(c);
                    auditoria.registrar(administrador.idUsuario(), "UPDATE", "configuracion", c.getIdConfiguracion(),
                            Map.of("nivel", nivelEducativo, "accion", "usa la configuración general"), ip);
                });
    }

    private void validarConfiguracion(ConfiguracionDto d) {
        if (d == null || d.horaEntrada() == null || d.horaCorte() == null || d.toleranciaMinutos() == null
                || d.plazoJustificacionDias() == null || d.umbralTardanzas() == null
                || d.umbralInasistencias() == null || d.desfaseRelojMinutos() == null) {
            throw new ReglaNegocioException("Complete todos los campos de la configuración");
        }
        String nivel = StringUtils.trimToNull(d.nivelEducativo());
        if (nivel != null && !NIVELES.contains(nivel)) {
            throw new ReglaNegocioException("Nivel no válido");
        }
        if (d.toleranciaMinutos() < 0 || d.toleranciaMinutos() > 120) {
            throw new ReglaNegocioException("La tolerancia debe estar entre 0 y 120 minutos");
        }
        if (!d.horaCorte().isAfter(d.horaEntrada().plusMinutes(d.toleranciaMinutos()))) {
            throw new ReglaNegocioException("La hora de corte debe ser posterior a la entrada más la tolerancia");
        }
        if (d.plazoJustificacionDias() < 0 || d.plazoJustificacionDias() > 30) {
            throw new ReglaNegocioException("El plazo de justificación debe estar entre 0 y 30 días");
        }
        if (d.umbralTardanzas() < 1 || d.umbralInasistencias() < 1) {
            throw new ReglaNegocioException("Los umbrales de alerta deben ser mayores que cero");
        }
        if (d.desfaseRelojMinutos() < 1 || d.desfaseRelojMinutos() > 120) {
            throw new ReglaNegocioException("El desfase de reloj debe estar entre 1 y 120 minutos");
        }
    }

    // =====================================================
    // CALENDARIO ESCOLAR
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<DiaCalendarioDto> calendario(int anio, int mes) {
        YearMonth periodoMes = YearMonth.of(anio, mes);
        return calendarioRepositorio.findByPeriodoAndFechaBetweenOrderByFechaAsc(periodoActivo(),
                        periodoMes.atDay(1), periodoMes.atEndOfMonth()).stream()
                .map(d -> new DiaCalendarioDto(d.getFecha(), Boolean.TRUE.equals(d.getEsLaborable()), d.getDescripcion()))
                .toList();
    }

    @Override
    @Transactional
    public DiaCalendarioDto guardarDia(LocalDate fecha, boolean esLaborable, String descripcion,
                                       UsuarioSesion administrador, String ip) {
        PeriodoAcademico periodo = periodoActivo();
        if (fecha.isBefore(periodo.getFechaInicio()) || fecha.isAfter(periodo.getFechaFin())) {
            throw new ReglaNegocioException("La fecha está fuera del año escolar");
        }
        if (!esLaborable && StringUtils.isBlank(descripcion)) {
            throw new ReglaNegocioException("Indique el motivo (feriado, suspensión por lluvias, etc.)");
        }

        CalendarioEscolar dia = calendarioRepositorio.findByPeriodoAndFecha(periodo, fecha).orElseGet(() -> {
            CalendarioEscolar nuevo = new CalendarioEscolar();
            nuevo.setPeriodo(periodo);
            nuevo.setFecha(fecha);
            return nuevo;
        });
        dia.setEsLaborable(esLaborable);
        dia.setDescripcion(StringUtils.left(StringUtils.defaultIfBlank(descripcion, "Día de clases").trim(), 150));
        calendarioRepositorio.save(dia);

        int retiradas = esLaborable ? 0 : retirarInasistenciasAutomaticas(fecha);

        auditoria.registrar(administrador.idUsuario(), "UPDATE", "calendario_escolar", dia.getIdCalendario(),
                Map.of("fecha", fecha.toString(), "laborable", esLaborable,
                        "descripcion", dia.getDescripcion(), "inasistencias_retiradas", retiradas), ip);
        return new DiaCalendarioDto(fecha, esLaborable, dia.getDescripcion());
    }

    /**
     * Retira las inasistencias que el sistema generó en un día que se declaró sin clases,
     * junto con sus avisos no enviados. Se conservan las que ya tienen un aviso enviado o
     * una justificación, para no perder lo que el apoderado ya recibió.
     */
    private int retirarInasistenciasAutomaticas(LocalDate fecha) {
        int retiradas = 0;
        for (RegistroAsistencia r : registroRepositorio.findByFechaAsistencia(fecha)) {
            if (!"AUTOMATICO".equals(r.getMetodoRegistro()) || r.getIngresoTardioEn() != null) {
                continue;
            }
            List<Notificacion> avisos = notificacionRepositorio.findByRegistro(r);
            boolean enviado = avisos.stream().anyMatch(n -> ServicioNotificacion.ENVIADA.equals(n.getEstado()));
            boolean justificado = !justificacionRepositorio.findByRegistroInAndEstado(List.of(r), "APROBADA").isEmpty()
                    || !justificacionRepositorio.findByRegistroInAndEstado(List.of(r), "PENDIENTE").isEmpty();
            if (enviado || justificado) {
                r.setObservacion("El día se declaró sin clases después del cierre");
                registroRepositorio.save(r);
                continue;
            }
            notificacionRepositorio.deleteAll(avisos);
            registroRepositorio.delete(r);
            retiradas++;
        }
        return retiradas;
    }

    // =====================================================
    // AUDITORÍA
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<AuditoriaDto> auditoria(LocalDate desde, LocalDate hasta) {
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        LocalDate inicio = desde != null ? desde : fin.minusDays(7);
        return auditoriaRepositorio.findTop300ByRealizadoEnBetweenOrderByRealizadoEnDesc(
                        inicio.atStartOfDay(), fin.plusDays(1).atStartOfDay()).stream()
                .map(a -> new AuditoriaDto(a.getIdAuditoria(), a.getRealizadoEn(),
                        a.getUsuario().getNombreUsuario(), a.getTipoOperacion(), a.getTablaAfectada(),
                        a.getIdRegistroAfectado(), a.getDetalle(), a.getDireccionIp()))
                .toList();
    }

    // =====================================================

    private PeriodoAcademico periodoActivo() {
        return periodoRepositorio.findByEstado("ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("No hay un año escolar activo"));
    }

    private AsignacionDto aDto(AsignacionDocente a) {
        return new AsignacionDto(a.getIdAsignacion(), a.getUsuario().getIdUsuario(), Formato.nombre(a.getUsuario()),
                a.getSeccion().getIdSeccion(), Formato.seccion(a.getSeccion()), a.getTipo());
    }

    private ConfiguracionDto aDto(Configuracion c) {
        return new ConfiguracionDto(c.getIdConfiguracion(), c.getNivelEducativo(), c.getHoraEntrada(),
                c.getToleranciaMinutos(), c.getHoraCorte(), c.getPlazoJustificacionDias(), c.getUmbralTardanzas(),
                c.getUmbralInasistencias(), c.getDesfaseRelojMinutos());
    }
}
