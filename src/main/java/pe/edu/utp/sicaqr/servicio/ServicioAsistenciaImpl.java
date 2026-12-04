package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.CorreccionPeticion;
import pe.edu.utp.sicaqr.dto.FilaAsistencia;
import pe.edu.utp.sicaqr.dto.RegistroDniPeticion;
import pe.edu.utp.sicaqr.dto.RegistroQrPeticion;
import pe.edu.utp.sicaqr.dto.ResultadoRegistro;
import pe.edu.utp.sicaqr.dto.VerificacionDniDto;
import pe.edu.utp.sicaqr.dto.ResumenDia;
import pe.edu.utp.sicaqr.dto.SeccionDto;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.modelo.CalendarioEscolar;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.Credencial;
import pe.edu.utp.sicaqr.modelo.Estudiante;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.CalendarioEscolarRepositorio;
import pe.edu.utp.sicaqr.repositorio.CredencialRepositorio;
import pe.edu.utp.sicaqr.repositorio.EstudianteRepositorio;
import pe.edu.utp.sicaqr.repositorio.JustificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;
import pe.edu.utp.sicaqr.repositorio.SeccionRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementación del registro y la consulta de asistencia.
 * La clasificación se delega a {@link ClasificadorAsistencia} y la bitácora
 * a {@link ServicioAuditoria}.
 */
@Service
public class ServicioAsistenciaImpl implements ServicioAsistencia {

    private final CredencialRepositorio credencialRepositorio;
    private final EstudianteRepositorio estudianteRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final ServicioHorario servicioHorario;
    private final CalendarioEscolarRepositorio calendarioRepositorio;
    private final RegistroAsistenciaRepositorio registroRepositorio;
    private final SeccionRepositorio seccionRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final ServicioAuditoria auditoria;
    private final ServicioNotificacion servicioNotificacion;
    private final ServicioAlertas servicioAlertas;
    private final ServicioAlcance servicioAlcance;
    private final JustificacionRepositorio justificacionRepositorio;

    public ServicioAsistenciaImpl(CredencialRepositorio credencialRepositorio,
                                  EstudianteRepositorio estudianteRepositorio,
                                  MatriculaRepositorio matriculaRepositorio,
                                  PeriodoAcademicoRepositorio periodoRepositorio,
                                  ServicioHorario servicioHorario,
                                  CalendarioEscolarRepositorio calendarioRepositorio,
                                  RegistroAsistenciaRepositorio registroRepositorio,
                                  SeccionRepositorio seccionRepositorio,
                                  UsuarioRepositorio usuarioRepositorio,
                                  ServicioAuditoria auditoria,
                                  ServicioNotificacion servicioNotificacion,
                                  ServicioAlertas servicioAlertas,
                                  ServicioAlcance servicioAlcance,
                                  JustificacionRepositorio justificacionRepositorio) {
        this.credencialRepositorio = credencialRepositorio;
        this.estudianteRepositorio = estudianteRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.servicioHorario = servicioHorario;
        this.calendarioRepositorio = calendarioRepositorio;
        this.registroRepositorio = registroRepositorio;
        this.seccionRepositorio = seccionRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.auditoria = auditoria;
        this.servicioNotificacion = servicioNotificacion;
        this.servicioAlertas = servicioAlertas;
        this.servicioAlcance = servicioAlcance;
        this.justificacionRepositorio = justificacionRepositorio;
    }

    // =====================================================
    // REGISTRO DE INGRESO
    // =====================================================

    @Override
    @Transactional
    public ResultadoRegistro registrarPorQr(RegistroQrPeticion peticion, UsuarioSesion usuario, String ip) {

        if (peticion == null || StringUtils.isBlank(peticion.token())) {
            throw new ReglaNegocioException("No se leyó ningún código");
        }

        UUID token = convertirUuid(peticion.token().trim(),
                "El código leído no es una credencial de SICA-QR");

        // Idempotencia (RNF-05): un envío repetido devuelve el registro existente
        UUID uuidSincronizacion = StringUtils.isBlank(peticion.uuidSincronizacion())
                ? UUID.randomUUID()
                : convertirUuid(peticion.uuidSincronizacion().trim(), "Identificador de envío no válido");

        Optional<RegistroAsistencia> yaRecibido = registroRepositorio.findByUuidSincronizacion(uuidSincronizacion);
        if (yaRecibido.isPresent()) {
            return aResultado(yaRecibido.get(), "Este registro ya había sido recibido");
        }

        Credencial credencial = credencialRepositorio.findByTokenUuidAndEstado(token, "ACTIVA")
                .orElseThrow(() -> new ReglaNegocioException(
                        "Credencial no válida o revocada. Use el registro por DNI."));

        return registrar(credencial.getEstudiante(), peticion.capturadoEn(), peticion.enviadoEn(),
                uuidSincronizacion, "QR", null, usuario, ip);
    }

    @Override
    @Transactional
    public ResultadoRegistro registrarPorDni(RegistroDniPeticion peticion, UsuarioSesion usuario, String ip) {

        String dni = peticion == null ? "" : StringUtils.trimToEmpty(peticion.dni());

        if (dni.length() != 8 || !StringUtils.isNumeric(dni)) {
            throw new ReglaNegocioException("El DNI debe tener 8 dígitos");
        }

        Estudiante estudiante = estudianteRepositorio.findByDni(dni)
                .orElseThrow(() -> new ReglaNegocioException("No se encontró un estudiante con ese DNI"));

        String observacion = StringUtils.defaultIfBlank(peticion.observacion(),
                "Registro por DNI: el estudiante no portó su credencial");

        return registrar(estudiante, null, null, UUID.randomUUID(), "MANUAL",
                StringUtils.left(observacion, 250), usuario, ip);
    }

    @Override
    @Transactional(readOnly = true)
    public VerificacionDniDto verificarDni(String dniEscrito) {
        String dni = StringUtils.trimToEmpty(dniEscrito);
        if (dni.length() != 8 || !StringUtils.isNumeric(dni)) {
            throw new ReglaNegocioException("El DNI debe tener 8 dígitos");
        }
        Estudiante estudiante = estudianteRepositorio.findByDni(dni)
                .orElseThrow(() -> new ReglaNegocioException("No se encontró un estudiante con ese DNI"));
        PeriodoAcademico periodo = periodoRepositorio.findByEstado("ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("No hay un año escolar activo"));
        Matricula matricula = matriculaRepositorio.findByEstudianteAndPeriodoAndEstado(estudiante, periodo, "ACTIVA")
                .orElseThrow(() -> new ReglaNegocioException(
                        Formato.nombre(estudiante) + " no tiene matrícula activa en el año escolar"));

        String registroHoy = registroRepositorio.findByMatriculaAndFechaAsistencia(matricula, LocalDate.now())
                .filter(r -> !"AUTOMATICO".equals(r.getMetodoRegistro()) || r.getIngresoTardioEn() != null)
                .map(r -> "Ya registró su ingreso hoy a las "
                        + Formato.hora(r.getIngresoTardioEn() != null ? r.getIngresoTardioEn() : r.getCapturadoEn()))
                .orElse(null);

        return new VerificacionDniDto(dni, estudiante.getCodigo(), Formato.nombre(estudiante),
                Formato.seccion(matricula.getSeccion()),
                estudiante.getFotoUrl() == null ? null : "/api/estudiantes/" + estudiante.getIdEstudiante() + "/foto",
                registroHoy);
    }

    /** Pasos comunes al registro por QR y por DNI. */
    private ResultadoRegistro registrar(Estudiante estudiante, LocalDateTime capturadoEn, LocalDateTime enviadoEn,
                                        UUID uuidSincronizacion, String metodo, String observacion,
                                        UsuarioSesion usuario, String ip) {

        LocalDateTime ahora = LocalDateTime.now();

        PeriodoAcademico periodo = periodoRepositorio.findByEstado("ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("No hay un año escolar activo"));

        Matricula matricula = matriculaRepositorio.findByEstudianteAndPeriodoAndEstado(estudiante, periodo, "ACTIVA")
                .orElseThrow(() -> new ReglaNegocioException(
                        Formato.nombre(estudiante) + " no tiene matrícula activa en el año escolar"));

        Configuracion configuracion = servicioHorario.configuracionDe(periodo,
                matricula.getSeccion().getGrado().getNivelEducativo());

        // Hora real de la lectura: se corrige el desfase del reloj del celular
        CorreccionReloj.Resultado lectura = CorreccionReloj.corregir(
                capturadoEn, enviadoEn, ahora, configuracion.getDesfaseRelojMinutos());
        capturadoEn = lectura.capturadoEn();
        LocalDate fecha = capturadoEn.toLocalDate();

        Optional<CalendarioEscolar> dia = calendarioRepositorio.findByPeriodoAndFecha(periodo, fecha);
        if (dia.isPresent() && !dia.get().getEsLaborable()) {
            throw new ReglaNegocioException("El " + Formato.fecha(fecha) + " no es día de clases ("
                    + dia.get().getDescripcion() + ")");
        }

        // RF-02: se clasifica con la hora de captura, no con la hora de llegada al servidor
        String estado = ClasificadorAsistencia.clasificar(
                capturadoEn.toLocalTime(),
                configuracion.getHoraEntrada(),
                configuracion.getToleranciaMinutos(),
                configuracion.getHoraCorte());

        // Lectura con más de 2 minutos de antigüedad: llegó desde la cola sin conexión
        boolean sinConexion = Duration.between(capturadoEn, ahora).toMinutes() >= 2;

        // Un registro por estudiante por día
        Optional<RegistroAsistencia> existente = registroRepositorio.findByMatriculaAndFechaAsistencia(matricula, fecha);
        if (existente.isPresent()) {
            return actualizarInasistenciaAutomatica(existente.get(), estado, capturadoEn, metodo, sinConexion,
                    lectura.requiereRevision(), usuario, ip);
        }

        RegistroAsistencia registro = new RegistroAsistencia();
        registro.setMatricula(matricula);
        registro.setUsuarioRegistro(usuarioRepositorio.getReferenceById(usuario.idUsuario()));
        registro.setFechaAsistencia(fecha);
        registro.setCapturadoEn(capturadoEn);
        registro.setRegistradoEn(ahora);
        registro.setEstado(estado);
        registro.setMetodoRegistro(metodo);
        registro.setUuidSincronizacion(uuidSincronizacion);
        registro.setOrigenRegistro(sinConexion ? "SIN_CONEXION" : "EN_LINEA");
        registro.setSincronizadoEn(sinConexion ? ahora : null);
        registro.setObservacion(observacion);
        registro.setRevisionReloj(lectura.requiereRevision());
        // Llegó después de la hora de corte: inasistencia, pero queda constancia de que vino
        if (ClasificadorAsistencia.INASISTENCIA.equals(estado)) {
            registro.setIngresoTardioEn(capturadoEn);
        }
        registroRepositorio.save(registro);

        auditoria.registrar(usuario.idUsuario(), "INSERT", "registro_asistencia", registro.getIdRegistro(),
                Map.of("estudiante", estudiante.getCodigo(), "estado", estado, "metodo", metodo), ip);

        servicioNotificacion.prepararPorIngreso(registro);
        servicioAlertas.evaluarMatricula(matricula, fecha);

        return aResultado(registro, mensajeSegunEstado(estado));
    }

    /**
     * El estudiante ya tiene registro en la fecha. Solo se acepta si es la inasistencia
     * que el sistema creó a la hora de corte:
     * <ul>
     *   <li>lectura tomada antes del corte (llegó tarde desde la cola sin conexión):
     *       reemplaza a la inasistencia y anula su aviso pendiente;</li>
     *   <li>lectura posterior al corte: la inasistencia se mantiene y se anota la hora de llegada.</li>
     * </ul>
     */
    private ResultadoRegistro actualizarInasistenciaAutomatica(RegistroAsistencia registro, String estado,
                                                               LocalDateTime capturadoEn, String metodo,
                                                               boolean sinConexion, boolean revisionReloj,
                                                               UsuarioSesion usuario, String ip) {
        String nombre = Formato.nombre(registro.getMatricula().getEstudiante());

        boolean automatica = "AUTOMATICO".equals(registro.getMetodoRegistro());
        if (!automatica || registro.getIngresoTardioEn() != null) {
            String hora = registro.getIngresoTardioEn() != null
                    ? Formato.hora(registro.getIngresoTardioEn())
                    : Formato.hora(registro.getCapturadoEn());
            throw new ReglaNegocioException(nombre + " ya registró su ingreso hoy a las " + hora);
        }

        if (ClasificadorAsistencia.INASISTENCIA.equals(estado)) {
            registro.setIngresoTardioEn(capturadoEn);
            registro.setRevisionReloj(revisionReloj);
            registroRepositorio.save(registro);
            // El aviso de «no registró su ingreso» se cambia por uno con la hora en que llegó
            servicioNotificacion.anularPendientes(registro);
            servicioNotificacion.prepararPorRegistro(registro);
            auditoria.registrar(usuario.idUsuario(), "UPDATE", "registro_asistencia", registro.getIdRegistro(),
                    Map.of("ingreso_tardio", Formato.hora(capturadoEn), "metodo", metodo), ip);
            return aResultado(registro, "Llegó después de la hora de corte: queda como inasistencia, "
                    + "con ingreso a las " + Formato.hora(capturadoEn));
        }

        String estadoAnterior = registro.getEstado();
        LocalDateTime ahora = LocalDateTime.now();
        registro.setEstado(estado);
        registro.setCapturadoEn(capturadoEn);
        registro.setRegistradoEn(ahora);
        registro.setMetodoRegistro(metodo);
        registro.setUsuarioRegistro(usuarioRepositorio.getReferenceById(usuario.idUsuario()));
        registro.setOrigenRegistro(sinConexion ? "SIN_CONEXION" : "EN_LINEA");
        registro.setSincronizadoEn(sinConexion ? ahora : null);
        registro.setRevisionReloj(revisionReloj);
        registro.setObservacion("Lectura recibida después de la hora de corte; reemplaza a la inasistencia automática");
        registroRepositorio.save(registro);

        servicioNotificacion.anularPendientes(registro);
        servicioNotificacion.prepararPorIngreso(registro);
        servicioAlertas.evaluarMatricula(registro.getMatricula(), registro.getFechaAsistencia());

        auditoria.registrar(usuario.idUsuario(), "UPDATE", "registro_asistencia", registro.getIdRegistro(),
                Map.of("estado_anterior", estadoAnterior, "estado_nuevo", estado, "metodo", metodo), ip);

        return aResultado(registro, mensajeSegunEstado(estado));
    }

    // =====================================================
    // CONSULTA (RF-04)
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<FilaAsistencia> consultar(Long idSeccion, LocalDate desde, LocalDate hasta, UsuarioSesion usuario) {
        LocalDate hoy = LocalDate.now();
        if (desde == null) desde = hoy;
        if (hasta == null) hasta = hoy;

        if (desde.isAfter(hasta)) {
            throw new ReglaNegocioException("La fecha inicial no puede ser posterior a la final");
        }

        servicioAlcance.verificar(usuario, idSeccion);

        List<RegistroAsistencia> registros = (idSeccion == null)
                ? registroRepositorio.findByFechaAsistenciaBetweenOrderByFechaAsistenciaDescCapturadoEnDesc(desde, hasta)
                : registroRepositorio.findByMatriculaSeccionIdSeccionAndFechaAsistenciaBetweenOrderByFechaAsistenciaDescCapturadoEnDesc(
                        idSeccion, desde, hasta);

        // El docente solo ve sus secciones
        Optional<Set<Long>> permitidas = servicioAlcance.seccionesPermitidas(usuario);
        if (permitidas.isPresent()) {
            registros = registros.stream()
                    .filter(r -> permitidas.get().contains(r.getMatricula().getSeccion().getIdSeccion()))
                    .toList();
        }

        Set<Long> justificados = registros.isEmpty() ? Set.of()
                : justificacionRepositorio.findByRegistroInAndEstado(registros, "APROBADA").stream()
                        .map(j -> j.getRegistro().getIdRegistro())
                        .collect(Collectors.toSet());

        return registros.stream().map(r -> aFila(r, justificados.contains(r.getIdRegistro()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FilaAsistencia> historial(String documento, UsuarioSesion usuario) {
        String valor = StringUtils.upperCase(StringUtils.trimToEmpty(documento));
        boolean esDni = valor.length() == 8 && StringUtils.isNumeric(valor);
        if (!esDni && !valor.startsWith("EST-")) {
            throw new ReglaNegocioException("Ingrese el DNI (8 dígitos) o el código del estudiante");
        }
        Estudiante estudiante = (esDni ? estudianteRepositorio.findByDni(valor) : estudianteRepositorio.findByCodigo(valor))
                .orElseThrow(() -> new ReglaNegocioException("No se encontró un estudiante con ese DNI o código"));
        PeriodoAcademico periodo = periodoRepositorio.findByEstado("ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("No hay un año escolar activo"));
        Matricula matricula = matriculaRepositorio.findByEstudianteAndPeriodo(estudiante, periodo)
                .orElseThrow(() -> new ReglaNegocioException(Formato.nombre(estudiante) + " no tiene matrícula este año"));
        servicioAlcance.verificar(usuario, matricula.getSeccion().getIdSeccion());

        List<RegistroAsistencia> registros = registroRepositorio
                .findByMatriculaAndFechaAsistenciaBetweenOrderByFechaAsistenciaAsc(
                        matricula, periodo.getFechaInicio(), periodo.getFechaFin());
        Set<Long> justificados = registros.isEmpty() ? Set.of()
                : justificacionRepositorio.findByRegistroInAndEstado(registros, "APROBADA").stream()
                        .map(j -> j.getRegistro().getIdRegistro())
                        .collect(Collectors.toSet());
        return registros.stream().map(r -> aFila(r, justificados.contains(r.getIdRegistro()))).toList();
    }

    @Override
    @Transactional
    public FilaAsistencia corregir(Long idRegistro, CorreccionPeticion p, UsuarioSesion administrador, String ip) {
        if (p == null || StringUtils.isBlank(p.motivo()) || !List.of(ClasificadorAsistencia.PUNTUAL,
                ClasificadorAsistencia.TARDANZA, ClasificadorAsistencia.INASISTENCIA).contains(p.estado())) {
            throw new ReglaNegocioException("Indique el estado correcto y el motivo de la corrección");
        }
        RegistroAsistencia registro = registroRepositorio.findById(idRegistro)
                .orElseThrow(() -> new ReglaNegocioException("El registro no existe"));
        String anterior = registro.getEstado();
        if (anterior.equals(p.estado())) {
            throw new ReglaNegocioException("El registro ya tiene ese estado");
        }

        registro.setEstado(p.estado());
        if (!ClasificadorAsistencia.INASISTENCIA.equals(p.estado())) {
            registro.setIngresoTardioEn(null);
        }
        registro.setRevisionReloj(false);
        registro.setObservacion(StringUtils.left("Corregido de " + anterior + " a " + p.estado() + ": "
                + p.motivo().trim(), 250));
        registroRepositorio.save(registro);

        // El aviso pendiente del estado anterior ya no corresponde
        servicioNotificacion.anularPendientes(registro);
        servicioNotificacion.prepararPorRegistro(registro);

        auditoria.registrar(administrador.idUsuario(), "UPDATE", "registro_asistencia", idRegistro,
                Map.of("estado_anterior", anterior, "estado_nuevo", p.estado(),
                        "motivo", StringUtils.left(p.motivo().trim(), 200)), ip);
        return aFila(registro, false);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenDia resumenDelDia(LocalDate fecha) {
        if (fecha == null) fecha = LocalDate.now();

        long matriculados = periodoRepositorio.findByEstado("ACTIVO")
                .map(p -> matriculaRepositorio.countByPeriodoAndEstado(p, "ACTIVA"))
                .orElse(0L);

        long puntuales = registroRepositorio.countByFechaAsistenciaAndEstado(fecha, ClasificadorAsistencia.PUNTUAL);
        long tardanzas = registroRepositorio.countByFechaAsistenciaAndEstado(fecha, ClasificadorAsistencia.TARDANZA);
        long faltas = registroRepositorio.countByFechaAsistenciaAndEstado(fecha, ClasificadorAsistencia.INASISTENCIA);
        long sinRegistro = Math.max(0, matriculados - registroRepositorio.countByFechaAsistencia(fecha));

        return new ResumenDia(fecha, matriculados, puntuales, tardanzas, faltas, sinRegistro);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SeccionDto> listarSecciones(UsuarioSesion usuario) {
        Optional<Set<Long>> permitidas = servicioAlcance.seccionesPermitidas(usuario);
        return seccionRepositorio.findByActivoTrueOrderByIdSeccionAsc().stream()
                .filter(s -> permitidas.map(p -> p.contains(s.getIdSeccion())).orElse(true))
                .map(s -> new SeccionDto(s.getIdSeccion(), Formato.seccion(s)))
                .toList();
    }

    // =====================================================
    // CONVERSIONES
    // =====================================================

    private UUID convertirUuid(String texto, String mensajeError) {
        try {
            return UUID.fromString(texto);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException(mensajeError);
        }
    }

    private String mensajeSegunEstado(String estado) {
        return switch (estado) {
            case ClasificadorAsistencia.PUNTUAL -> "Ingreso puntual registrado";
            case ClasificadorAsistencia.TARDANZA -> "Ingreso registrado como tardanza";
            default -> "Llegó después de la hora de corte: se registra como inasistencia";
        };
    }

    private ResultadoRegistro aResultado(RegistroAsistencia r, String mensaje) {
        Estudiante e = r.getMatricula().getEstudiante();
        return new ResultadoRegistro(
                r.getIdRegistro(),
                e.getCodigo(),
                Formato.nombre(e),
                Formato.seccion(r.getMatricula().getSeccion()),
                e.getFotoUrl() == null ? null : "/api/estudiantes/" + e.getIdEstudiante() + "/foto",
                Formato.hora(r.getIngresoTardioEn() != null ? r.getIngresoTardioEn() : r.getCapturadoEn()),
                r.getEstado(),
                r.getMetodoRegistro(),
                mensaje);
    }

    private FilaAsistencia aFila(RegistroAsistencia r, boolean justificado) {
        Estudiante e = r.getMatricula().getEstudiante();
        return new FilaAsistencia(
                r.getIdRegistro(),
                r.getFechaAsistencia(),
                e.getCodigo(),
                Formato.nombre(e),
                Formato.seccion(r.getMatricula().getSeccion()),
                Formato.hora(r.getCapturadoEn()),
                r.getEstado(),
                r.getMetodoRegistro(),
                r.getOrigenRegistro(),
                justificado,
                r.getIngresoTardioEn() == null ? null : Formato.hora(r.getIngresoTardioEn()),
                Boolean.TRUE.equals(r.getRevisionReloj()));
    }
}
