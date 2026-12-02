package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.AlertaDto;
import pe.edu.utp.sicaqr.dto.EnvioPeticion;
import pe.edu.utp.sicaqr.dto.JustificacionDto;
import pe.edu.utp.sicaqr.dto.JustificacionPeticion;
import pe.edu.utp.sicaqr.dto.NotificacionDto;
import pe.edu.utp.sicaqr.dto.SeguimientoPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.modelo.Alerta;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.Estudiante;
import pe.edu.utp.sicaqr.modelo.Justificacion;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.AlertaRepositorio;
import pe.edu.utp.sicaqr.repositorio.EstudianteRepositorio;
import pe.edu.utp.sicaqr.repositorio.JustificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.AccesoDenegadoException;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Implementación del seguimiento: justificaciones, alertas y avisos. */
@Service
public class ServicioSeguimientoImpl implements ServicioSeguimiento {

    private static final Set<String> ESTADOS_ALERTA = Set.of("EN_ATENCION", "ATENDIDA");

    private final JustificacionRepositorio justificacionRepositorio;
    private final AlertaRepositorio alertaRepositorio;
    private final NotificacionRepositorio notificacionRepositorio;
    private final EstudianteRepositorio estudianteRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final RegistroAsistenciaRepositorio registroRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final ServicioHorario servicioHorario;
    private final ServicioAlcance servicioAlcance;
    private final ServicioNotificacion servicioNotificacion;
    private final ServicioAuditoria auditoria;

    public ServicioSeguimientoImpl(JustificacionRepositorio justificacionRepositorio,
                                   AlertaRepositorio alertaRepositorio,
                                   NotificacionRepositorio notificacionRepositorio,
                                   EstudianteRepositorio estudianteRepositorio,
                                   MatriculaRepositorio matriculaRepositorio,
                                   PeriodoAcademicoRepositorio periodoRepositorio,
                                   RegistroAsistenciaRepositorio registroRepositorio,
                                   UsuarioRepositorio usuarioRepositorio,
                                   ServicioHorario servicioHorario,
                                   ServicioAlcance servicioAlcance,
                                   ServicioNotificacion servicioNotificacion,
                                   ServicioAuditoria auditoria) {
        this.justificacionRepositorio = justificacionRepositorio;
        this.alertaRepositorio = alertaRepositorio;
        this.notificacionRepositorio = notificacionRepositorio;
        this.estudianteRepositorio = estudianteRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.registroRepositorio = registroRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.servicioHorario = servicioHorario;
        this.servicioAlcance = servicioAlcance;
        this.servicioNotificacion = servicioNotificacion;
        this.auditoria = auditoria;
    }

    // =====================================================
    // JUSTIFICACIONES (RF-05)
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<JustificacionDto> listarJustificaciones(UsuarioSesion usuario) {
        Optional<Set<Long>> permitidas = servicioAlcance.seccionesPermitidas(usuario);
        return justificacionRepositorio.findAllByOrderByPresentadaEnDesc().stream()
                .filter(j -> permitidas.map(p -> p.contains(
                        j.getRegistro().getMatricula().getSeccion().getIdSeccion())).orElse(true))
                .map(this::aDto)
                .toList();
    }

    @Override
    @Transactional
    public JustificacionDto registrarJustificacion(JustificacionPeticion p, UsuarioSesion administrador, String ip) {
        if (p == null || StringUtils.isAnyBlank(p.dni(), p.motivo()) || p.fecha() == null) {
            throw new ReglaNegocioException("Indique el DNI del estudiante, la fecha y el motivo");
        }
        Estudiante estudiante = estudianteRepositorio.findByDni(p.dni().trim())
                .orElseThrow(() -> new ReglaNegocioException("No se encontró un estudiante con ese DNI"));
        PeriodoAcademico periodo = periodoRepositorio.findByEstado("ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("No hay un año escolar activo"));
        Matricula matricula = matriculaRepositorio.findByEstudianteAndPeriodo(estudiante, periodo)
                .orElseThrow(() -> new ReglaNegocioException(Formato.nombre(estudiante) + " no tiene matrícula"));

        RegistroAsistencia registro = registroRepositorio.findByMatriculaAndFechaAsistencia(matricula, p.fecha())
                .orElseThrow(() -> new ReglaNegocioException(Formato.nombre(estudiante)
                        + " no tiene registro de asistencia el " + Formato.fecha(p.fecha())));
        if (ClasificadorAsistencia.PUNTUAL.equals(registro.getEstado())) {
            throw new ReglaNegocioException("Ese día el ingreso fue puntual: no hay nada que justificar");
        }
        if (justificacionRepositorio.findFirstByRegistroAndEstadoIn(registro, List.of("PENDIENTE", "APROBADA"))
                .isPresent()) {
            throw new ReglaNegocioException("Esa fecha ya tiene una justificación registrada");
        }

        Configuracion configuracion = servicioHorario.configuracionDe(periodo,
                matricula.getSeccion().getGrado().getNivelEducativo());
        LocalDate limite = p.fecha().plusDays(configuracion.getPlazoJustificacionDias());
        if (LocalDate.now().isAfter(limite)) {
            throw new ReglaNegocioException("Venció el plazo para justificar: "
                    + configuracion.getPlazoJustificacionDias() + " días después de la falta");
        }

        LocalDateTime ahora = LocalDateTime.now();
        Justificacion j = new Justificacion();
        j.setRegistro(registro);
        j.setUsuarioRegistro(usuarioRepositorio.getReferenceById(administrador.idUsuario()));
        j.setUsuarioRevisor(usuarioRepositorio.getReferenceById(administrador.idUsuario()));
        j.setMotivo(StringUtils.left(p.motivo().trim(), 100));
        j.setObservacion(StringUtils.trimToNull(p.observacion()));
        j.setEstado("APROBADA");
        j.setPresentadaEn(ahora);
        j.setRevisadaEn(ahora);
        j.setComentarioRevision("Presentada por el apoderado y aprobada por dirección");
        justificacionRepositorio.save(j);

        // Si el aviso de la falta aún no se envió, ya no hace falta enviarlo
        servicioNotificacion.anularPendientes(registro);

        auditoria.registrar(administrador.idUsuario(), "INSERT", "justificacion", j.getIdJustificacion(),
                Map.of("estudiante", estudiante.getCodigo(), "fecha", p.fecha().toString(),
                        "estado_asistencia", registro.getEstado(), "motivo", j.getMotivo()), ip);
        return aDto(j);
    }

    // =====================================================
    // ALERTAS (RF-08, RF-09)
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<AlertaDto> listarAlertas(UsuarioSesion usuario) {
        Optional<Set<Long>> permitidas = servicioAlcance.seccionesPermitidas(usuario);
        return alertaRepositorio.findAllByOrderByGeneradaEnDesc().stream()
                .filter(a -> permitidas.map(p -> p.contains(a.getMatricula().getSeccion().getIdSeccion()))
                        .orElse(true))
                .map(this::aDto)
                .toList();
    }

    @Override
    @Transactional
    public AlertaDto atenderAlerta(Long idAlerta, SeguimientoPeticion p, UsuarioSesion usuario, String ip) {
        Alerta alerta = alertaRepositorio.findById(idAlerta)
                .orElseThrow(() -> new ReglaNegocioException("La alerta no existe"));
        if (!servicioAlcance.puedeVer(usuario, alerta.getMatricula().getSeccion().getIdSeccion())) {
            throw new AccesoDenegadoException();
        }
        if (p == null || !ESTADOS_ALERTA.contains(p.estado())) {
            throw new ReglaNegocioException("Indique si la alerta está en atención o atendida");
        }
        if ("ATENDIDA".equals(alerta.getEstado())) {
            throw new ReglaNegocioException("La alerta ya fue atendida");
        }
        if (StringUtils.isBlank(p.observacion())) {
            throw new ReglaNegocioException("Describa la acción realizada, por ejemplo: entrevista con el apoderado");
        }

        String anterior = alerta.getEstado();
        alerta.setEstado(p.estado());
        alerta.setObservacion(p.observacion().trim());
        alerta.setUsuarioAtencion(usuarioRepositorio.getReferenceById(usuario.idUsuario()));
        if ("ATENDIDA".equals(p.estado())) {
            alerta.setAtendidaEn(LocalDateTime.now());
        }
        alertaRepositorio.save(alerta);

        auditoria.registrar(usuario.idUsuario(), "UPDATE", "alerta", idAlerta,
                Map.of("estado_anterior", anterior, "estado_nuevo", p.estado()), ip);
        return aDto(alerta);
    }

    // =====================================================
    // AVISOS AL APODERADO (RF-06)
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<NotificacionDto> listarNotificaciones(String estado) {
        List<Notificacion> avisos = StringUtils.isBlank(estado)
                ? notificacionRepositorio.findAllByOrderByCreadaEnDesc()
                : notificacionRepositorio.findByEstadoOrderByCreadaEnAsc(estado);
        return avisos.stream().map(this::aDto).toList();
    }

    @Override
    @Transactional
    public NotificacionDto registrarEnvio(Long idNotificacion, EnvioPeticion p, UsuarioSesion usuario, String ip) {
        Notificacion aviso = notificacionRepositorio.findById(idNotificacion)
                .orElseThrow(() -> new ReglaNegocioException("El aviso no existe"));
        if (ServicioNotificacion.ENVIADA.equals(aviso.getEstado())
                || ServicioNotificacion.ANULADA.equals(aviso.getEstado())) {
            throw new ReglaNegocioException("El aviso ya no está pendiente");
        }
        if (p == null) {
            throw new ReglaNegocioException("Indique si el mensaje se envió");
        }

        aviso.setNumeroIntentos(aviso.getNumeroIntentos() + 1);
        aviso.setUsuarioEnvio(usuarioRepositorio.getReferenceById(usuario.idUsuario()));
        if (p.enviado()) {
            aviso.setEstado(ServicioNotificacion.ENVIADA);
            aviso.setEnviadaEn(LocalDateTime.now());
            aviso.setDetalleError(null);
        } else {
            aviso.setEstado(ServicioNotificacion.FALLIDA);
            aviso.setDetalleError(StringUtils.left(StringUtils.defaultIfBlank(p.detalle(),
                    "No se pudo enviar"), 250));
        }
        notificacionRepositorio.save(aviso);

        auditoria.registrar(usuario.idUsuario(), "UPDATE", "notificacion", idNotificacion,
                Map.of("estado", aviso.getEstado(), "canal", aviso.getCanal()), ip);
        return aDto(aviso);
    }

    // =====================================================
    // CONVERSIONES
    // =====================================================

    private JustificacionDto aDto(Justificacion j) {
        Matricula m = j.getRegistro().getMatricula();
        return new JustificacionDto(
                j.getIdJustificacion(),
                Formato.nombre(m.getEstudiante()),
                Formato.seccion(m.getSeccion()),
                j.getRegistro().getFechaAsistencia(),
                j.getRegistro().getEstado(),
                j.getMotivo(),
                j.getEstado(),
                j.getPresentadaEn(),
                Formato.nombre(j.getUsuarioRevisor()),
                j.getObservacion());
    }

    private AlertaDto aDto(Alerta a) {
        return new AlertaDto(
                a.getIdAlerta(),
                Formato.nombre(a.getMatricula().getEstudiante()),
                Formato.seccion(a.getMatricula().getSeccion()),
                a.getTipo(),
                a.getNivel(),
                a.getCantidadAcumulada(),
                a.getEstado(),
                a.getGeneradaEn(),
                a.getMesReferencia(),
                a.getObservacion(),
                Formato.nombre(a.getUsuarioAtencion()),
                a.getAtendidaEn());
    }

    private NotificacionDto aDto(Notificacion n) {
        Estudiante estudiante = n.getRegistro() != null
                ? n.getRegistro().getMatricula().getEstudiante()
                : n.getAlerta().getMatricula().getEstudiante();
        String enlace = "WHATSAPP".equals(n.getCanal())
                ? ServicioNotificacion.enlaceWhatsApp(n.getDestino(), n.getMensaje())
                : null;
        return new NotificacionDto(
                n.getIdNotificacion(),
                n.getApoderado().getNombres() + " " + n.getApoderado().getApellidos(),
                Formato.nombre(estudiante),
                n.getCanal(),
                n.getDestino(),
                n.getMensaje(),
                n.getEstado(),
                n.getNumeroIntentos(),
                n.getCreadaEn(),
                n.getDetalleError(),
                n.getTipo(),
                enlace,
                Formato.nombre(n.getUsuarioEnvio()),
                n.getEnviadaEn());
    }
}
