package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.AlertaDto;
import pe.edu.utp.sicaqr.dto.DocumentoAdjunto;
import pe.edu.utp.sicaqr.dto.EnvioPeticion;
import pe.edu.utp.sicaqr.dto.EstadoEnvioDto;
import pe.edu.utp.sicaqr.dto.JustificacionDto;
import pe.edu.utp.sicaqr.dto.JustificacionPeticion;
import pe.edu.utp.sicaqr.dto.NotificacionDto;
import pe.edu.utp.sicaqr.dto.PorJustificarDto;
import pe.edu.utp.sicaqr.dto.RevisionPeticion;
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
import pe.edu.utp.sicaqr.seguridad.Roles;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Implementación del seguimiento: justificaciones, alertas y avisos. */
@Service
public class ServicioSeguimientoImpl implements ServicioSeguimiento {

    private static final Set<String> ESTADOS_ALERTA = Set.of("EN_ATENCION", "ATENDIDA");
    private static final long TAMANIO_MAXIMO_DOCUMENTO = 5L * 1024 * 1024;
    private static final Map<String, String> TIPOS_DOCUMENTO =
            Map.of("pdf", "application/pdf", "jpg", "image/jpeg", "png", "image/png");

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
    private final Path directorioDocumentos;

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
                                   ServicioAuditoria auditoria,
                                   @Value("${sicaqr.justificaciones.directorio:justificaciones}") String directorioDocumentos) {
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
        this.directorioDocumentos = Path.of(directorioDocumentos);
    }

    // =====================================================
    // JUSTIFICACIONES (RF-05, RF-06)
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
    @Transactional(readOnly = true)
    public List<PorJustificarDto> listarPorJustificar(UsuarioSesion usuario) {
        PeriodoAcademico periodo = periodoRepositorio.findByEstado("ACTIVO").orElse(null);
        if (periodo == null) {
            return List.of();
        }
        // Plazo más largo entre los niveles; luego cada registro se compara con el de su nivel
        int plazoMaximo = Stream.of("INICIAL", "PRIMARIA", "SECUNDARIA")
                .mapToInt(nivel -> servicioHorario.configuracionDe(periodo, nivel).getPlazoJustificacionDias())
                .max().orElse(0);
        LocalDate hoy = LocalDate.now();
        List<RegistroAsistencia> faltas = registroRepositorio
                .findByFechaAsistenciaBetweenOrderByFechaAsistenciaDescCapturadoEnDesc(hoy.minusDays(plazoMaximo), hoy)
                .stream()
                .filter(r -> !ClasificadorAsistencia.PUNTUAL.equals(r.getEstado()))
                .filter(r -> servicioAlcance.puedeVer(usuario, r.getMatricula().getSeccion().getIdSeccion()))
                .toList();
        if (faltas.isEmpty()) {
            return List.of();
        }
        Set<Long> yaJustificadas = justificacionRepositorio
                .findByRegistroInAndEstadoIn(faltas, List.of("PENDIENTE", "APROBADA")).stream()
                .map(j -> j.getRegistro().getIdRegistro())
                .collect(Collectors.toSet());

        Map<String, Integer> plazoPorNivel = new HashMap<>();
        return faltas.stream()
                .filter(r -> !yaJustificadas.contains(r.getIdRegistro()))
                .map(r -> {
                    Matricula m = r.getMatricula();
                    int plazo = plazoPorNivel.computeIfAbsent(m.getSeccion().getGrado().getNivelEducativo(),
                            nivel -> servicioHorario.configuracionDe(periodo, nivel).getPlazoJustificacionDias());
                    LocalDate limite = r.getFechaAsistencia().plusDays(plazo);
                    boolean inasistencia = ClasificadorAsistencia.INASISTENCIA.equals(r.getEstado());
                    return limite.isBefore(hoy) ? null : new PorJustificarDto(
                            r.getIdRegistro(), m.getEstudiante().getDni(), m.getEstudiante().getCodigo(),
                            Formato.nombre(m.getEstudiante()), Formato.seccion(m.getSeccion()),
                            r.getFechaAsistencia(), r.getEstado(),
                            inasistencia ? null : Formato.hora(r.getCapturadoEn()), limite);
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    @Transactional
    public JustificacionDto registrarJustificacion(JustificacionPeticion p, byte[] documento,
                                                   UsuarioSesion usuario, String ip) {
        if (p == null || StringUtils.isAnyBlank(p.dni(), p.motivo()) || p.fecha() == null) {
            throw new ReglaNegocioException("Indique el DNI del estudiante, la fecha y el motivo");
        }
        if (documento == null || documento.length == 0) {
            throw new ReglaNegocioException("Adjunte el documento de sustento: una foto o el PDF");
        }
        if (documento.length > TAMANIO_MAXIMO_DOCUMENTO) {
            throw new ReglaNegocioException("El documento no debe superar los 5 MB");
        }
        String extension = extensionDocumento(documento);
        if (extension == null) {
            throw new ReglaNegocioException("El documento debe ser una imagen JPG o PNG, o un PDF");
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
            throw new ReglaNegocioException("Esa fecha ya tiene una justificación pendiente o aprobada");
        }

        Configuracion configuracion = servicioHorario.configuracionDe(periodo,
                matricula.getSeccion().getGrado().getNivelEducativo());
        LocalDate limite = p.fecha().plusDays(configuracion.getPlazoJustificacionDias());
        if (LocalDate.now().isAfter(limite)) {
            throw new ReglaNegocioException("Venció el plazo para justificar: "
                    + configuracion.getPlazoJustificacionDias() + " días después de la falta");
        }

        // La dirección y el administrador deciden al registrar; lo que registra el auxiliar
        // queda pendiente para la dirección o el tutor (CU-06)
        boolean apruebaAlRegistrar = Roles.DIRECCION.equals(usuario.rol()) || Roles.ADMINISTRADOR.equals(usuario.rol());
        LocalDateTime ahora = LocalDateTime.now();
        Justificacion j = new Justificacion();
        j.setRegistro(registro);
        j.setUsuarioRegistro(usuarioRepositorio.getReferenceById(usuario.idUsuario()));
        j.setMotivo(StringUtils.left(p.motivo().trim(), 100));
        j.setObservacion(StringUtils.trimToNull(p.observacion()));
        j.setPresentadaEn(ahora);
        if (apruebaAlRegistrar) {
            j.setEstado("APROBADA");
            j.setUsuarioRevisor(usuarioRepositorio.getReferenceById(usuario.idUsuario()));
            j.setRevisadaEn(ahora);
        } else {
            j.setEstado("PENDIENTE");
        }
        justificacionRepositorio.save(j);
        if (apruebaAlRegistrar) {
            // Si el aviso de la falta aún no se envió, ya no hace falta enviarlo
            servicioNotificacion.anularPendientes(registro);
        }

        // El documento se guarda fuera de la carpeta pública: puede contener datos de salud
        String nombre = "justificacion-" + j.getIdJustificacion() + "." + extension;
        try {
            Files.createDirectories(directorioDocumentos);
            Files.write(directorioDocumentos.resolve(nombre), documento);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el documento de sustento", e);
        }
        j.setDocumentoUrl(nombre);
        justificacionRepositorio.save(j);

        auditoria.registrar(usuario.idUsuario(), "INSERT", "justificacion", j.getIdJustificacion(),
                Map.of("estudiante", estudiante.getCodigo(), "fecha", p.fecha().toString(),
                        "estado_asistencia", registro.getEstado(), "motivo", j.getMotivo(),
                        "estado", j.getEstado()), ip);
        return aDto(j);
    }

    @Override
    @Transactional
    public JustificacionDto revisarJustificacion(Long idJustificacion, RevisionPeticion p,
                                                 UsuarioSesion usuario, String ip) {
        Justificacion j = justificacionRepositorio.findById(idJustificacion)
                .orElseThrow(() -> new ReglaNegocioException("La justificación no existe"));
        Long idSeccion = j.getRegistro().getMatricula().getSeccion().getIdSeccion();
        // La dirección y el administrador revisan todas; el docente, solo las de su tutoría
        if (Roles.DOCENTE.equals(usuario.rol()) && !servicioAlcance.esTutor(usuario, idSeccion)) {
            throw new AccesoDenegadoException();
        }
        if (!"PENDIENTE".equals(j.getEstado())) {
            throw new ReglaNegocioException("La justificación ya fue revisada");
        }
        if (p == null) {
            throw new ReglaNegocioException("Indique si aprueba o rechaza la justificación");
        }
        if (!p.aprobar() && StringUtils.isBlank(p.comentario())) {
            throw new ReglaNegocioException("Indique el motivo del rechazo");
        }

        j.setEstado(p.aprobar() ? "APROBADA" : "RECHAZADA");
        j.setUsuarioRevisor(usuarioRepositorio.getReferenceById(usuario.idUsuario()));
        j.setRevisadaEn(LocalDateTime.now());
        j.setComentarioRevision(StringUtils.trimToNull(p.comentario()));
        justificacionRepositorio.save(j);

        if (p.aprobar()) {
            // Si el aviso de la falta aún no se envió, ya no hace falta enviarlo
            servicioNotificacion.anularPendientes(j.getRegistro());
        }
        auditoria.registrar(usuario.idUsuario(), "UPDATE", "justificacion", idJustificacion,
                Map.of("estado_anterior", "PENDIENTE", "estado_nuevo", j.getEstado()), ip);
        return aDto(j);
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentoAdjunto documentoJustificacion(Long idJustificacion, UsuarioSesion usuario) {
        Justificacion j = justificacionRepositorio.findById(idJustificacion)
                .orElseThrow(() -> new ReglaNegocioException("La justificación no existe"));
        servicioAlcance.verificar(usuario, j.getRegistro().getMatricula().getSeccion().getIdSeccion());
        if (j.getDocumentoUrl() == null) {
            return null;
        }
        Path archivo = directorioDocumentos.resolve(Path.of(j.getDocumentoUrl()).getFileName());
        try {
            if (!Files.exists(archivo)) {
                return null;
            }
            String extension = StringUtils.substringAfterLast(archivo.getFileName().toString(), ".");
            return new DocumentoAdjunto(Files.readAllBytes(archivo),
                    TIPOS_DOCUMENTO.getOrDefault(extension, "application/octet-stream"));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el documento de sustento", e);
        }
    }

    /** Reconoce el formato por sus primeros bytes, no por el nombre del archivo. */
    static String extensionDocumento(byte[] b) {
        if (b == null || b.length < 4) {
            return null;
        }
        if (b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') {
            return "pdf";
        }
        return ServicioEstudiantesImpl.extensionImagen(b);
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
        aviso.setCanal("WHATSAPP");
        aviso.setDestino(servicioNotificacion.celularParaEnviar(aviso));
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

    @Override
    @Transactional
    public int descartarAvisos(LocalDate desde, LocalDate hasta, UsuarioSesion usuario, String ip) {
        if (hasta == null || hasta.isAfter(LocalDate.now())) {
            throw new ReglaNegocioException("Indique hasta qué fecha descartar; no puede ser una fecha futura");
        }
        LocalDate inicio = desde != null ? desde : LocalDate.of(2000, 1, 1);
        if (inicio.isAfter(hasta)) {
            throw new ReglaNegocioException("La fecha inicial es posterior a la final");
        }
        List<Notificacion> avisos = notificacionRepositorio.findByEstadoInAndCreadaEnBetween(
                List.of(ServicioNotificacion.PENDIENTE, ServicioNotificacion.FALLIDA),
                inicio.atStartOfDay(), hasta.atTime(LocalTime.MAX));
        avisos.forEach(aviso -> {
            aviso.setEstado(ServicioNotificacion.ANULADA);
            aviso.setDetalleError("Descartado desde la cola de avisos");
        });
        notificacionRepositorio.saveAll(avisos);
        auditoria.registrar(usuario.idUsuario(), "UPDATE", "notificacion", null,
                Map.of("accion", "descartar avisos", "desde", Formato.fecha(inicio),
                        "hasta", Formato.fecha(hasta), "cantidad", avisos.size()), ip);
        return avisos.size();
    }

    @Override
    public EstadoEnvioDto estadoEnvio() {
        return servicioNotificacion.estadoEnvio();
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
                j.getObservacion(),
                Formato.nombre(j.getUsuarioRegistro()),
                j.getDocumentoUrl() != null,
                j.getRevisadaEn(),
                j.getComentarioRevision());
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
        // Un aviso por enviar muestra el celular al que saldrá; los demás, a dónde se enviaron
        boolean porEnviar = ServicioNotificacion.PENDIENTE.equals(n.getEstado())
                || ServicioNotificacion.FALLIDA.equals(n.getEstado());
        String destino = porEnviar ? servicioNotificacion.celularParaEnviar(n) : n.getDestino();
        String enlace = porEnviar && ServicioNotificacion.celularValido(destino)
                ? ServicioNotificacion.enlaceWhatsApp(destino, n.getMensaje())
                : null;
        return new NotificacionDto(
                n.getIdNotificacion(),
                n.getApoderado().getNombres() + " " + n.getApoderado().getApellidos(),
                Formato.nombre(estudiante),
                n.getCanal(),
                destino,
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
