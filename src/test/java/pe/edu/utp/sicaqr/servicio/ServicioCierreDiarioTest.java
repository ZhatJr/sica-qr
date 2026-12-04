package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.edu.utp.sicaqr.modelo.CalendarioEscolar;
import pe.edu.utp.sicaqr.modelo.Configuracion;
import pe.edu.utp.sicaqr.modelo.Grado;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.modelo.Seccion;
import pe.edu.utp.sicaqr.modelo.Usuario;
import pe.edu.utp.sicaqr.repositorio.CalendarioEscolarRepositorio;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.RegistroAsistenciaRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de {@link ServicioCierreDiario} con dobles de prueba (Mockito): los repositorios
 * se simulan, así se prueba la regla sin base de datos.
 * Horario: corte 09:00 en primaria y 09:30 en inicial; el cierre espera 15 minutos.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ServicioCierreDiarioTest {

    private static final LocalDate MARTES = LocalDate.of(2026, 11, 24);

    @Mock private PeriodoAcademicoRepositorio periodoRepositorio;
    @Mock private CalendarioEscolarRepositorio calendarioRepositorio;
    @Mock private MatriculaRepositorio matriculaRepositorio;
    @Mock private RegistroAsistenciaRepositorio registroRepositorio;
    @Mock private UsuarioRepositorio usuarioRepositorio;
    @Mock private ServicioHorario servicioHorario;
    @Mock private ServicioNotificacion servicioNotificacion;
    @Mock private ServicioAuditoria auditoria;

    @InjectMocks
    private ServicioCierreDiario servicio;

    private PeriodoAcademico periodo;
    private Matricula ana;
    private Matricula beto;
    private Matricula carla;

    @BeforeEach
    void preparar() {
        periodo = new PeriodoAcademico();
        periodo.setEstado("ACTIVO");
        periodo.setFechaInicio(LocalDate.of(2026, 3, 9));
        periodo.setFechaFin(LocalDate.of(2026, 12, 18));
        when(periodoRepositorio.findByEstado("ACTIVO")).thenReturn(Optional.of(periodo));
        when(calendarioRepositorio.findByPeriodoAndFecha(periodo, MARTES)).thenReturn(Optional.empty());

        ana = matricula(1L, "PRIMARIA");
        beto = matricula(2L, "PRIMARIA");
        carla = matricula(3L, "INICIAL");
        when(matriculaRepositorio.findByPeriodoAndEstado(periodo, "ACTIVA")).thenReturn(List.of(ana, beto, carla));

        Usuario admin = new Usuario();
        admin.setIdUsuario(1L);
        when(servicioHorario.configuracionDe(periodo, "PRIMARIA")).thenReturn(configuracion(LocalTime.of(9, 0), admin));
        when(servicioHorario.configuracionDe(periodo, "INICIAL")).thenReturn(configuracion(LocalTime.of(9, 30), admin));
        when(usuarioRepositorio.getReferenceById(any())).thenReturn(admin);
        when(registroRepositorio.save(any(RegistroAsistencia.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("A las 09:50 crea la inasistencia de quien no tiene registro y prepara su aviso")
    void creaLasInasistenciasQueFaltan() {
        when(registroRepositorio.findByFechaAsistencia(MARTES)).thenReturn(List.of(registroDe(ana)));

        int creadas = servicio.generarInasistencias(MARTES, MARTES.atTime(9, 50), null);

        assertEquals(2, creadas);   // beto (primaria) y carla (inicial)
        ArgumentCaptor<RegistroAsistencia> guardado = ArgumentCaptor.forClass(RegistroAsistencia.class);
        verify(registroRepositorio, times(2)).save(guardado.capture());
        guardado.getAllValues().forEach(r -> {
            assertEquals(ClasificadorAsistencia.INASISTENCIA, r.getEstado());
            assertEquals("AUTOMATICO", r.getMetodoRegistro());
        });
        verify(servicioNotificacion, times(2)).prepararPorRegistro(any(RegistroAsistencia.class));
    }

    @Test
    @DisplayName("Ejecutarlo otra vez no duplica: si todos tienen registro no crea nada")
    void esIdempotente() {
        when(registroRepositorio.findByFechaAsistencia(MARTES))
                .thenReturn(List.of(registroDe(ana), registroDe(beto), registroDe(carla)));

        assertEquals(0, servicio.generarInasistencias(MARTES, MARTES.atTime(10, 0), null));
        verify(registroRepositorio, never()).save(any(RegistroAsistencia.class));
    }

    @Test
    @DisplayName("A las 09:20 solo cierra primaria: inicial aún espera las lecturas en cola")
    void cadaNivelSeCierraASuHora() {
        when(registroRepositorio.findByFechaAsistencia(MARTES)).thenReturn(List.of());

        int creadas = servicio.generarInasistencias(MARTES, MARTES.atTime(9, 20), null);

        assertEquals(2, creadas);   // ana y beto; carla (inicial, corte 09:30) todavía no
        verify(auditoria).registrar(eq(1L), eq("INSERT"), eq("registro_asistencia"), any(), any(), any());
    }

    @Test
    @DisplayName("Antes del corte más 15 minutos no crea inasistencias")
    void antesDeLaEsperaNoHaceNada() {
        when(registroRepositorio.findByFechaAsistencia(MARTES)).thenReturn(List.of());

        assertEquals(0, servicio.generarInasistencias(MARTES, MARTES.atTime(9, 10), null));
        verify(registroRepositorio, never()).save(any(RegistroAsistencia.class));
    }

    @Test
    @DisplayName("Un día marcado sin clases no genera inasistencias")
    void diaSinClases() {
        CalendarioEscolar feriado = new CalendarioEscolar();
        feriado.setEsLaborable(false);
        when(calendarioRepositorio.findByPeriodoAndFecha(periodo, MARTES)).thenReturn(Optional.of(feriado));

        assertEquals(0, servicio.generarInasistencias(MARTES, MARTES.atTime(12, 0), null));
        verify(registroRepositorio, never()).findByFechaAsistencia(any());
    }

    @Test
    @DisplayName("Sábado sin registro en el calendario: no es día de clases")
    void finDeSemana() {
        LocalDate sabado = LocalDate.of(2026, 11, 28);
        when(calendarioRepositorio.findByPeriodoAndFecha(periodo, sabado)).thenReturn(Optional.empty());

        assertEquals(0, servicio.generarInasistencias(sabado, sabado.atTime(12, 0), null));
    }

    // ---------- datos de prueba ----------

    private static Matricula matricula(Long id, String nivel) {
        Grado grado = new Grado();
        grado.setNivelEducativo(nivel);
        Seccion seccion = new Seccion();
        seccion.setIdSeccion(id);
        seccion.setGrado(grado);
        Matricula m = new Matricula();
        m.setIdMatricula(id);
        m.setSeccion(seccion);
        m.setEstado("ACTIVA");
        return m;
    }

    private static RegistroAsistencia registroDe(Matricula m) {
        RegistroAsistencia r = new RegistroAsistencia();
        r.setMatricula(m);
        return r;
    }

    private static Configuracion configuracion(LocalTime corte, Usuario creador) {
        Configuracion c = new Configuracion();
        c.setHoraCorte(corte);
        c.setUsuarioCreador(creador);
        return c;
    }
}
