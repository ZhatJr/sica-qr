package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.PeriodoDto;
import pe.edu.utp.sicaqr.dto.PromocionEstudianteDto;
import pe.edu.utp.sicaqr.dto.PromocionPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.modelo.CalendarioEscolar;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.Credencial;
import pe.edu.utp.sicaqr.modelo.Estudiante;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.Seccion;
import pe.edu.utp.sicaqr.repositorio.AsignacionDocenteRepositorio;
import pe.edu.utp.sicaqr.repositorio.CalendarioEscolarRepositorio;
import pe.edu.utp.sicaqr.repositorio.ConfiguracionRepositorio;
import pe.edu.utp.sicaqr.repositorio.CredencialRepositorio;
import pe.edu.utp.sicaqr.repositorio.EstudianteRepositorio;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.SeccionRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Implementación del cambio de año escolar. */
@Service
public class ServicioAnioEscolarImpl implements ServicioAnioEscolar {

    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final ConfiguracionRepositorio configuracionRepositorio;
    private final CalendarioEscolarRepositorio calendarioRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final SeccionRepositorio seccionRepositorio;
    private final EstudianteRepositorio estudianteRepositorio;
    private final CredencialRepositorio credencialRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final AsignacionDocenteRepositorio asignacionRepositorio;
    private final ServicioAuditoria auditoria;

    public ServicioAnioEscolarImpl(PeriodoAcademicoRepositorio periodoRepositorio,
                                   ConfiguracionRepositorio configuracionRepositorio,
                                   CalendarioEscolarRepositorio calendarioRepositorio,
                                   MatriculaRepositorio matriculaRepositorio,
                                   SeccionRepositorio seccionRepositorio,
                                   EstudianteRepositorio estudianteRepositorio,
                                   CredencialRepositorio credencialRepositorio,
                                   UsuarioRepositorio usuarioRepositorio,
                                   AsignacionDocenteRepositorio asignacionRepositorio,
                                   ServicioAuditoria auditoria) {
        this.periodoRepositorio = periodoRepositorio;
        this.configuracionRepositorio = configuracionRepositorio;
        this.calendarioRepositorio = calendarioRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.seccionRepositorio = seccionRepositorio;
        this.estudianteRepositorio = estudianteRepositorio;
        this.credencialRepositorio = credencialRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.asignacionRepositorio = asignacionRepositorio;
        this.auditoria = auditoria;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PeriodoDto> listar() {
        return periodoRepositorio.findAllByOrderByAnioDesc().stream()
                .map(p -> new PeriodoDto(p.getIdPeriodo(), p.getAnio(), p.getFechaInicio(), p.getFechaFin(),
                        p.getEstado(), matriculaRepositorio.countByPeriodoAndEstado(p, "ACTIVA")))
                .toList();
    }

    @Override
    @Transactional
    public PeriodoDto crear(int anio, LocalDate inicio, LocalDate fin, UsuarioSesion administrador, String ip) {
        if (inicio == null || fin == null || !fin.isAfter(inicio)) {
            throw new ReglaNegocioException("La fecha de fin debe ser posterior a la de inicio");
        }
        if (inicio.getYear() != anio) {
            throw new ReglaNegocioException("La fecha de inicio debe pertenecer al año " + anio);
        }
        if (periodoRepositorio.existsByAnio(anio)) {
            throw new ReglaNegocioException("El año escolar " + anio + " ya existe");
        }
        PeriodoAcademico actual = periodoActivo();

        PeriodoAcademico nuevo = new PeriodoAcademico();
        nuevo.setAnio(anio);
        nuevo.setFechaInicio(inicio);
        nuevo.setFechaFin(fin);
        nuevo.setEstado("PLANIFICADO");
        periodoRepositorio.save(nuevo);

        // Se copia el horario vigente (general y por nivel)
        for (Configuracion c : configuracionRepositorio.findByPeriodoAndActivoTrue(actual)) {
            Configuracion copia = new Configuracion();
            copia.setPeriodo(nuevo);
            copia.setUsuarioCreador(usuarioRepositorio.getReferenceById(administrador.idUsuario()));
            copia.setNivelEducativo(c.getNivelEducativo());
            copia.setHoraEntrada(c.getHoraEntrada());
            copia.setToleranciaMinutos(c.getToleranciaMinutos());
            copia.setHoraCorte(c.getHoraCorte());
            copia.setPlazoJustificacionDias(c.getPlazoJustificacionDias());
            copia.setUmbralTardanzas(c.getUmbralTardanzas());
            copia.setUmbralInasistencias(c.getUmbralInasistencias());
            copia.setDesfaseRelojMinutos(c.getDesfaseRelojMinutos());
            copia.setVigenteDesde(inicio);
            copia.setActivo(true);
            configuracionRepositorio.save(copia);
        }

        // Calendario base: lunes a viernes con clases; los feriados se marcan después
        for (LocalDate d = inicio; !d.isAfter(fin); d = d.plusDays(1)) {
            boolean finDeSemana = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
            CalendarioEscolar dia = new CalendarioEscolar();
            dia.setPeriodo(nuevo);
            dia.setFecha(d);
            dia.setEsLaborable(!finDeSemana);
            dia.setDescripcion(finDeSemana ? "Fin de semana" : "Día de clases");
            calendarioRepositorio.save(dia);
        }

        auditoria.registrar(administrador.idUsuario(), "INSERT", "periodo_academico", nuevo.getIdPeriodo(),
                Map.of("anio", anio, "inicio", inicio.toString(), "fin", fin.toString()), ip);
        return new PeriodoDto(nuevo.getIdPeriodo(), anio, inicio, fin, nuevo.getEstado(), 0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromocionEstudianteDto> estudiantesParaPromover(Long idPeriodoNuevo, Long idSeccionOrigen) {
        PeriodoAcademico nuevo = planificado(idPeriodoNuevo);
        Seccion origen = seccionRepositorio.findById(idSeccionOrigen)
                .orElseThrow(() -> new ReglaNegocioException("La sección no existe"));

        return matriculaRepositorio.findBySeccionAndPeriodo(origen, periodoActivo()).stream()
                .filter(m -> "ACTIVA".equals(m.getEstado()))
                .map(Matricula::getEstudiante)
                .sorted(Comparator.comparing(Estudiante::getApellidos).thenComparing(Estudiante::getNombres))
                .map(e -> new PromocionEstudianteDto(e.getIdEstudiante(), e.getCodigo(), Formato.nombre(e),
                        matriculaRepositorio.findByEstudianteAndPeriodo(e, nuevo)
                                .map(m -> Formato.seccion(m.getSeccion())).orElse(null)))
                .toList();
    }

    @Override
    @Transactional
    public int promover(Long idPeriodoNuevo, PromocionPeticion p, UsuarioSesion administrador, String ip) {
        PeriodoAcademico nuevo = planificado(idPeriodoNuevo);
        if (p == null || p.idSeccionDestino() == null || p.idsEstudiantes() == null || p.idsEstudiantes().isEmpty()) {
            throw new ReglaNegocioException("Seleccione la sección de destino y al menos un estudiante");
        }
        Seccion destino = seccionRepositorio.findById(p.idSeccionDestino())
                .orElseThrow(() -> new ReglaNegocioException("La sección de destino no existe"));

        int matriculados = 0;
        for (Estudiante e : estudianteRepositorio.findAllById(p.idsEstudiantes())) {
            if (matriculaRepositorio.findByEstudianteAndPeriodo(e, nuevo).isPresent()) {
                continue;   // ya matriculado en el año nuevo
            }
            Matricula m = new Matricula();
            m.setEstudiante(e);
            m.setSeccion(destino);
            m.setPeriodo(nuevo);
            m.setFechaMatricula(LocalDate.now());
            m.setEstado("ACTIVA");
            matriculaRepositorio.save(m);
            matriculados++;
        }

        auditoria.registrar(administrador.idUsuario(), "INSERT", "matricula", null,
                Map.of("anio", nuevo.getAnio(), "seccion_destino", Formato.seccion(destino),
                        "cantidad", matriculados), ip);
        return matriculados;
    }

    @Override
    @Transactional
    public PeriodoDto activar(Long idPeriodoNuevo, UsuarioSesion administrador, String ip) {
        PeriodoAcademico nuevo = planificado(idPeriodoNuevo);
        PeriodoAcademico actual = periodoActivo();
        if (configuracionRepositorio.findByPeriodoAndActivoTrue(nuevo).isEmpty()) {
            throw new ReglaNegocioException("El año nuevo no tiene configuración de horario");
        }

        // Matrículas del año que termina
        int finalizadas = 0;
        for (Matricula m : matriculaRepositorio.findByPeriodoAndEstado(actual, "ACTIVA")) {
            m.setEstado("FINALIZADA");
            matriculaRepositorio.save(m);
            finalizadas++;
        }
        actual.setEstado("CERRADO");
        periodoRepositorio.saveAndFlush(actual);   // solo puede haber un año ACTIVO

        nuevo.setEstado("ACTIVO");
        periodoRepositorio.save(nuevo);

        // Quien no sigue en el colegio (egresó o se fue) ya no usa su credencial
        Set<Long> continuan = matriculaRepositorio.findByPeriodoAndEstado(nuevo, "ACTIVA").stream()
                .map(m -> m.getEstudiante().getIdEstudiante())
                .collect(Collectors.toSet());
        int vencidas = 0;
        for (Credencial c : credencialRepositorio.findByEstado("ACTIVA")) {
            if (!continuan.contains(c.getEstudiante().getIdEstudiante())) {
                c.setEstado("VENCIDA");
                c.setVenceEn(LocalDateTime.now());
                credencialRepositorio.save(c);
                vencidas++;
            }
        }

        auditoria.registrar(administrador.idUsuario(), "UPDATE", "periodo_academico", nuevo.getIdPeriodo(),
                Map.of("anio_cerrado", actual.getAnio(), "anio_activo", nuevo.getAnio(),
                        "matriculas_finalizadas", finalizadas, "credenciales_vencidas", vencidas), ip);
        return new PeriodoDto(nuevo.getIdPeriodo(), nuevo.getAnio(), nuevo.getFechaInicio(), nuevo.getFechaFin(),
                nuevo.getEstado(), continuan.size());
    }

    // =====================================================

    @Override
    @Transactional
    public void cancelar(Long idPeriodoNuevo, UsuarioSesion administrador, String ip) {
        PeriodoAcademico nuevo = planificado(idPeriodoNuevo);
        long matriculas = matriculaRepositorio.countByPeriodoAndEstado(nuevo, "ACTIVA");
        // Primero lo que depende del año y al final el año
        asignacionRepositorio.deleteByPeriodo(nuevo);
        matriculaRepositorio.deleteByPeriodo(nuevo);
        calendarioRepositorio.deleteByPeriodo(nuevo);
        configuracionRepositorio.deleteByPeriodo(nuevo);
        periodoRepositorio.delete(nuevo);

        auditoria.registrar(administrador.idUsuario(), "DELETE", "periodo_academico", idPeriodoNuevo,
                Map.of("anio", nuevo.getAnio(), "matriculas_borradas", matriculas), ip);
    }

    @Override
    @Transactional
    public void quitarMatricula(Long idPeriodoNuevo, Long idEstudiante, UsuarioSesion administrador, String ip) {
        PeriodoAcademico nuevo = planificado(idPeriodoNuevo);
        Estudiante estudiante = estudianteRepositorio.findById(idEstudiante)
                .orElseThrow(() -> new ReglaNegocioException("El estudiante no existe"));
        Matricula matricula = matriculaRepositorio.findByEstudianteAndPeriodo(estudiante, nuevo)
                .orElseThrow(() -> new ReglaNegocioException(Formato.nombre(estudiante)
                        + " no está matriculado en el año " + nuevo.getAnio()));
        matriculaRepositorio.delete(matricula);

        auditoria.registrar(administrador.idUsuario(), "DELETE", "matricula", matricula.getIdMatricula(),
                Map.of("estudiante", estudiante.getCodigo(), "anio", nuevo.getAnio(),
                        "seccion", Formato.seccion(matricula.getSeccion())), ip);
    }

    private PeriodoAcademico periodoActivo() {
        return periodoRepositorio.findByEstado("ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("No hay un año escolar activo"));
    }

    private PeriodoAcademico planificado(Long idPeriodo) {
        PeriodoAcademico p = periodoRepositorio.findById(idPeriodo)
                .orElseThrow(() -> new ReglaNegocioException("El año escolar no existe"));
        if (!"PLANIFICADO".equals(p.getEstado())) {
            throw new ReglaNegocioException("El año " + p.getAnio() + " ya no está en planificación");
        }
        return p;
    }
}
