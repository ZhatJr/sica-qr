package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.PuntoTendencia;
import pe.edu.utp.sicaqr.dto.ResumenDia;
import pe.edu.utp.sicaqr.dto.SeccionDia;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Indicadores y datos de los gráficos del panel principal (V02).
 * El docente ve solo las secciones que tiene asignadas.
 */
@Service
public class ServicioPanel {

    private static final int MAXIMO_DIAS = 90;

    private final RegistroAsistenciaRepositorio registroRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final ServicioAlcance servicioAlcance;

    public ServicioPanel(RegistroAsistenciaRepositorio registroRepositorio,
                         MatriculaRepositorio matriculaRepositorio,
                         PeriodoAcademicoRepositorio periodoRepositorio,
                         ServicioAlcance servicioAlcance) {
        this.registroRepositorio = registroRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.servicioAlcance = servicioAlcance;
    }

    /** Totales del día: puntuales, tardanzas, inasistencias y estudiantes aún sin registro. */
    @Transactional(readOnly = true)
    public ResumenDia resumen(LocalDate fecha, UsuarioSesion usuario) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now();
        Optional<Set<Long>> permitidas = servicioAlcance.seccionesPermitidas(usuario);
        long matriculados = matriculasActivas(permitidas).size();
        List<RegistroAsistencia> registros = filtrar(registroRepositorio.findByFechaAsistencia(dia), permitidas);

        long puntuales = contar(registros, ClasificadorAsistencia.PUNTUAL);
        long tardanzas = contar(registros, ClasificadorAsistencia.TARDANZA);
        long faltas = contar(registros, ClasificadorAsistencia.INASISTENCIA);
        return new ResumenDia(dia, matriculados, puntuales, tardanzas, faltas,
                Math.max(0, matriculados - registros.size()));
    }

    /** Asistencia de cada día con registros en los últimos días indicados (máximo 90). */
    @Transactional(readOnly = true)
    public List<PuntoTendencia> tendencia(int dias, UsuarioSesion usuario) {
        int rango = Math.max(1, Math.min(dias, MAXIMO_DIAS));
        LocalDate hasta = LocalDate.now();
        LocalDate desde = hasta.minusDays(rango - 1L);
        Optional<Set<Long>> permitidas = servicioAlcance.seccionesPermitidas(usuario);

        Map<LocalDate, List<RegistroAsistencia>> porDia = new TreeMap<>(filtrar(
                registroRepositorio.findByFechaAsistenciaBetweenOrderByFechaAsistenciaDescCapturadoEnDesc(desde, hasta),
                permitidas).stream().collect(Collectors.groupingBy(RegistroAsistencia::getFechaAsistencia)));

        List<PuntoTendencia> puntos = new ArrayList<>();
        porDia.forEach((dia, registros) -> {
            long puntuales = contar(registros, ClasificadorAsistencia.PUNTUAL);
            long tardanzas = contar(registros, ClasificadorAsistencia.TARDANZA);
            long faltas = contar(registros, ClasificadorAsistencia.INASISTENCIA);
            puntos.add(new PuntoTendencia(dia, puntuales, tardanzas, faltas,
                    porcentaje(puntuales + tardanzas, registros.size())));
        });
        return puntos;
    }

    /** Asistencia de cada sección en el día, de menor a mayor porcentaje. */
    @Transactional(readOnly = true)
    public List<SeccionDia> porSeccion(LocalDate fecha, UsuarioSesion usuario) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now();
        Optional<Set<Long>> permitidas = servicioAlcance.seccionesPermitidas(usuario);

        Map<Long, List<Matricula>> matriculas = matriculasActivas(permitidas).stream()
                .collect(Collectors.groupingBy(m -> m.getSeccion().getIdSeccion()));
        Map<Long, List<RegistroAsistencia>> registros = filtrar(registroRepositorio.findByFechaAsistencia(dia),
                permitidas).stream()
                .collect(Collectors.groupingBy(r -> r.getMatricula().getSeccion().getIdSeccion()));

        List<SeccionDia> lista = new ArrayList<>();
        matriculas.forEach((idSeccion, miembros) -> {
            List<RegistroAsistencia> delDia = registros.getOrDefault(idSeccion, List.of());
            long puntuales = contar(delDia, ClasificadorAsistencia.PUNTUAL);
            long tardanzas = contar(delDia, ClasificadorAsistencia.TARDANZA);
            long faltas = contar(delDia, ClasificadorAsistencia.INASISTENCIA);
            lista.add(new SeccionDia(idSeccion, Formato.seccion(miembros.get(0).getSeccion()), miembros.size(),
                    puntuales, tardanzas, faltas, Math.max(0, miembros.size() - delDia.size()),
                    porcentaje(puntuales + tardanzas, miembros.size())));
        });
        lista.sort(Comparator.comparingDouble(SeccionDia::porcentajeAsistencia).thenComparing(SeccionDia::seccion));
        return lista;
    }

    // =====================================================

    private List<Matricula> matriculasActivas(Optional<Set<Long>> permitidas) {
        return periodoRepositorio.findByEstado("ACTIVO")
                .map(p -> matriculaRepositorio.findByPeriodoAndEstado(p, "ACTIVA"))
                .orElse(List.of()).stream()
                .filter(m -> permitidas.map(s -> s.contains(m.getSeccion().getIdSeccion())).orElse(true))
                .toList();
    }

    private static List<RegistroAsistencia> filtrar(List<RegistroAsistencia> registros, Optional<Set<Long>> permitidas) {
        return permitidas.isEmpty() ? registros : registros.stream()
                .filter(r -> permitidas.get().contains(r.getMatricula().getSeccion().getIdSeccion()))
                .toList();
    }

    private static long contar(List<RegistroAsistencia> registros, String estado) {
        return registros.stream().filter(r -> estado.equals(r.getEstado())).count();
    }

    private static double porcentaje(long parte, long total) {
        return total == 0 ? 0 : Math.round(parte * 1000.0 / total) / 10.0;
    }
}
