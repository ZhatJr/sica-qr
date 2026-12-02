package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.modelo.Alerta;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.AlertaRepositorio;
import pe.edu.utp.sicaqr.repositorio.JustificacionRepositorio;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Generación de alertas por acumulación de tardanzas e inasistencias en el mes (RF-08).
 * Los niveles los decide {@link EvaluadorAlertas}; cada nivel se genera una sola vez por
 * mes. Las alertas preventivas y críticas preparan un aviso al apoderado.
 */
@Service
public class ServicioAlertas {

    private final AlertaRepositorio alertaRepositorio;
    private final RegistroAsistenciaRepositorio registroRepositorio;
    private final JustificacionRepositorio justificacionRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final ServicioHorario servicioHorario;
    private final ServicioNotificacion servicioNotificacion;

    public ServicioAlertas(AlertaRepositorio alertaRepositorio,
                           RegistroAsistenciaRepositorio registroRepositorio,
                           JustificacionRepositorio justificacionRepositorio,
                           MatriculaRepositorio matriculaRepositorio,
                           PeriodoAcademicoRepositorio periodoRepositorio,
                           ServicioHorario servicioHorario,
                           ServicioNotificacion servicioNotificacion) {
        this.alertaRepositorio = alertaRepositorio;
        this.registroRepositorio = registroRepositorio;
        this.justificacionRepositorio = justificacionRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.servicioHorario = servicioHorario;
        this.servicioNotificacion = servicioNotificacion;
    }

    /** Evalúa a todas las matrículas activas en el mes de la fecha indicada. */
    @Transactional
    public void evaluarMes(LocalDate fecha) {
        periodoRepositorio.findByEstado("ACTIVO").ifPresent(periodo ->
                matriculaRepositorio.findByPeriodoAndEstado(periodo, "ACTIVA")
                        .forEach(m -> evaluarMatricula(m, fecha)));
    }

    /** Evalúa una matrícula en el mes de la fecha indicada y crea las alertas que correspondan. */
    @Transactional
    public void evaluarMatricula(Matricula matricula, LocalDate fecha) {
        LocalDate inicioMes = fecha.withDayOfMonth(1);
        LocalDate finMes = fecha.withDayOfMonth(fecha.lengthOfMonth());

        List<RegistroAsistencia> registros = registroRepositorio
                .findByMatriculaAndFechaAsistenciaBetweenOrderByFechaAsistenciaAsc(matricula, inicioMes, finMes);
        if (registros.isEmpty()) {
            return;
        }

        Set<Long> justificados = justificacionRepositorio.findByRegistroInAndEstado(registros, "APROBADA").stream()
                .map(j -> j.getRegistro().getIdRegistro())
                .collect(Collectors.toSet());

        List<RegistroAsistencia> sinJustificar = registros.stream()
                .filter(r -> !justificados.contains(r.getIdRegistro()))
                .toList();

        int tardanzas = (int) sinJustificar.stream()
                .filter(r -> ClasificadorAsistencia.TARDANZA.equals(r.getEstado())).count();
        int inasistencias = (int) sinJustificar.stream()
                .filter(r -> ClasificadorAsistencia.INASISTENCIA.equals(r.getEstado())).count();
        int seguidas = EvaluadorAlertas.rachaMaxima(registros.stream()
                .map(r -> ClasificadorAsistencia.INASISTENCIA.equals(r.getEstado())
                        && !justificados.contains(r.getIdRegistro()))
                .toList());

        Configuracion configuracion = servicioHorario.configuracionDe(matricula.getPeriodo(),
                matricula.getSeccion().getGrado().getNivelEducativo());

        for (String nivel : EvaluadorAlertas.nivelesTardanzas(tardanzas, configuracion.getUmbralTardanzas())) {
            crearSiNoExiste(matricula, "TARDANZAS", nivel, tardanzas, inicioMes);
        }
        for (String nivel : EvaluadorAlertas.nivelesInasistencias(inasistencias, seguidas,
                configuracion.getUmbralInasistencias())) {
            crearSiNoExiste(matricula, "INASISTENCIAS", nivel, inasistencias, inicioMes);
        }
    }

    private void crearSiNoExiste(Matricula matricula, String tipo, String nivel, int cantidad, LocalDate mes) {
        if (alertaRepositorio.existsByMatriculaAndTipoAndNivelAndMesReferencia(matricula, tipo, nivel, mes)) {
            return;
        }
        Alerta alerta = new Alerta();
        alerta.setMatricula(matricula);
        alerta.setTipo(tipo);
        alerta.setNivel(nivel);
        alerta.setCantidadAcumulada(cantidad);
        alerta.setMesReferencia(mes);
        alerta.setEstado("PENDIENTE");
        alertaRepositorio.save(alerta);

        if (!EvaluadorAlertas.INFORMATIVA.equals(nivel)) {
            servicioNotificacion.prepararPorAlerta(alerta);
        }
    }
}
