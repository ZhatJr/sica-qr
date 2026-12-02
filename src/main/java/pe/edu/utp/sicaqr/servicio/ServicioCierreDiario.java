package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.modelo.CalendarioEscolar;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.CalendarioEscolarRepositorio;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Cierre del registro de ingreso de cada día de clases.
 * Pasada la hora de corte más {@link #MINUTOS_ESPERA} minutos, crea la INASISTENCIA
 * (método AUTOMATICO) de cada matrícula activa que no tiene registro en el día y prepara
 * el aviso al apoderado. Es idempotente: ejecutarlo varias veces no duplica registros.
 */
@Service
public class ServicioCierreDiario {

    /** Espera tras la hora de corte para que lleguen las lecturas de la cola sin conexión. */
    public static final int MINUTOS_ESPERA = 15;

    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final CalendarioEscolarRepositorio calendarioRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final RegistroAsistenciaRepositorio registroRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final ServicioHorario servicioHorario;
    private final ServicioNotificacion servicioNotificacion;
    private final ServicioAuditoria auditoria;

    public ServicioCierreDiario(PeriodoAcademicoRepositorio periodoRepositorio,
                                CalendarioEscolarRepositorio calendarioRepositorio,
                                MatriculaRepositorio matriculaRepositorio,
                                RegistroAsistenciaRepositorio registroRepositorio,
                                UsuarioRepositorio usuarioRepositorio,
                                ServicioHorario servicioHorario,
                                ServicioNotificacion servicioNotificacion,
                                ServicioAuditoria auditoria) {
        this.periodoRepositorio = periodoRepositorio;
        this.calendarioRepositorio = calendarioRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.registroRepositorio = registroRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.servicioHorario = servicioHorario;
        this.servicioNotificacion = servicioNotificacion;
        this.auditoria = auditoria;
    }

    /**
     * Genera las inasistencias de una fecha.
     *
     * @param fecha      día que se cierra
     * @param ahora      hora actual del servidor
     * @param idEjecutor usuario que lo ejecuta a mano; null cuando lo ejecuta la tarea programada
     * @return cantidad de inasistencias creadas
     */
    @Transactional
    public int generarInasistencias(LocalDate fecha, LocalDateTime ahora, Long idEjecutor) {

        Optional<PeriodoAcademico> periodoActivo = periodoRepositorio.findByEstado("ACTIVO");
        if (periodoActivo.isEmpty()) {
            return 0;
        }
        PeriodoAcademico periodo = periodoActivo.get();

        if (fecha.isBefore(periodo.getFechaInicio()) || fecha.isAfter(periodo.getFechaFin())
                || !esDiaDeClases(periodo, fecha)) {
            return 0;
        }

        Set<Long> conRegistro = registroRepositorio.findByFechaAsistencia(fecha).stream()
                .map(r -> r.getMatricula().getIdMatricula())
                .collect(Collectors.toSet());

        // Cada nivel educativo puede tener su propia hora de corte
        Map<String, List<Matricula>> pendientesPorNivel = matriculaRepositorio
                .findByPeriodoAndEstado(periodo, "ACTIVA").stream()
                .filter(m -> !conRegistro.contains(m.getIdMatricula()))
                .collect(Collectors.groupingBy(m -> m.getSeccion().getGrado().getNivelEducativo()));

        int creadas = 0;
        for (Map.Entry<String, List<Matricula>> nivel : pendientesPorNivel.entrySet()) {
            Configuracion configuracion = servicioHorario.configuracionDe(periodo, nivel.getKey());
            LocalDateTime horaCorte = fecha.atTime(configuracion.getHoraCorte());

            if (ahora.isBefore(horaCorte.plusMinutes(MINUTOS_ESPERA))) {
                continue;
            }

            Long idUsuario = idEjecutor != null ? idEjecutor : configuracion.getUsuarioCreador().getIdUsuario();

            for (Matricula matricula : nivel.getValue()) {
                RegistroAsistencia registro = new RegistroAsistencia();
                registro.setMatricula(matricula);
                registro.setUsuarioRegistro(usuarioRepositorio.getReferenceById(idUsuario));
                registro.setFechaAsistencia(fecha);
                registro.setCapturadoEn(horaCorte);
                registro.setRegistradoEn(ahora);
                registro.setEstado(ClasificadorAsistencia.INASISTENCIA);
                registro.setMetodoRegistro("AUTOMATICO");
                registro.setUuidSincronizacion(UUID.randomUUID());
                registro.setOrigenRegistro("EN_LINEA");
                registro.setObservacion("Sin registro de ingreso a la hora de corte");
                registroRepositorio.save(registro);

                servicioNotificacion.prepararPorRegistro(registro);
                creadas++;
            }

            if (!nivel.getValue().isEmpty()) {
                auditoria.registrar(idUsuario, "INSERT", "registro_asistencia", null,
                        Map.of("proceso", "inasistencia automática",
                                "fecha", fecha.toString(),
                                "nivel", nivel.getKey(),
                                "cantidad", nivel.getValue().size()),
                        null);
            }
        }
        return creadas;
    }

    /**
     * Día de clases según el calendario escolar. Si la fecha no está en el calendario,
     * se considera de clases de lunes a viernes.
     */
    private boolean esDiaDeClases(PeriodoAcademico periodo, LocalDate fecha) {
        Optional<CalendarioEscolar> dia = calendarioRepositorio.findByPeriodoAndFecha(periodo, fecha);
        if (dia.isPresent()) {
            return Boolean.TRUE.equals(dia.get().getEsLaborable());
        }
        DayOfWeek diaSemana = fecha.getDayOfWeek();
        return diaSemana != DayOfWeek.SATURDAY && diaSemana != DayOfWeek.SUNDAY;
    }
}
