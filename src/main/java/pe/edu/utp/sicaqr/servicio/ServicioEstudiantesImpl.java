package pe.edu.utp.sicaqr.servicio;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.EstudianteAdminDto;
import pe.edu.utp.sicaqr.dto.EstudiantePeticion;
import pe.edu.utp.sicaqr.dto.RetiroPeticion;
import pe.edu.utp.sicaqr.dto.UsuarioSesion;
import pe.edu.utp.sicaqr.modelo.Apoderado;
import pe.edu.utp.sicaqr.modelo.Credencial;
import pe.edu.utp.sicaqr.modelo.Estudiante;
import pe.edu.utp.sicaqr.modelo.EstudianteApoderado;
import pe.edu.utp.sicaqr.modelo.Matricula;
import pe.edu.utp.sicaqr.modelo.PeriodoAcademico;
import pe.edu.utp.sicaqr.modelo.Seccion;
import pe.edu.utp.sicaqr.repositorio.ApoderadoRepositorio;
import pe.edu.utp.sicaqr.repositorio.CredencialRepositorio;
import pe.edu.utp.sicaqr.repositorio.EstudianteApoderadoRepositorio;
import pe.edu.utp.sicaqr.repositorio.EstudianteRepositorio;
import pe.edu.utp.sicaqr.repositorio.MatriculaRepositorio;
import pe.edu.utp.sicaqr.repositorio.PeriodoAcademicoRepositorio;
import pe.edu.utp.sicaqr.repositorio.SeccionRepositorio;
import pe.edu.utp.sicaqr.repositorio.UsuarioRepositorio;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Implementación del registro de estudiantes.
 * Sin el consentimiento firmado del apoderado no se registra al estudiante,
 * porque sus datos son de un menor de edad (Ley N.° 29733).
 */
@Service
public class ServicioEstudiantesImpl implements ServicioEstudiantes {

    /** Versión vigente del aviso de privacidad que firma el apoderado. */
    public static final String VERSION_CONSENTIMIENTO = "v1";

    private static final long TAMANIO_MAXIMO_FOTO = 2L * 1024 * 1024;
    private static final Set<String> ESTADOS_RETIRO = Set.of("RETIRADA", "TRASLADADA");

    private final EstudianteRepositorio estudianteRepositorio;
    private final ApoderadoRepositorio apoderadoRepositorio;
    private final EstudianteApoderadoRepositorio vinculoRepositorio;
    private final MatriculaRepositorio matriculaRepositorio;
    private final PeriodoAcademicoRepositorio periodoRepositorio;
    private final SeccionRepositorio seccionRepositorio;
    private final CredencialRepositorio credencialRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final ServicioCredencial servicioCredencial;
    private final ServicioAuditoria auditoria;
    private final Path directorioFotos;

    public ServicioEstudiantesImpl(EstudianteRepositorio estudianteRepositorio,
                                   ApoderadoRepositorio apoderadoRepositorio,
                                   EstudianteApoderadoRepositorio vinculoRepositorio,
                                   MatriculaRepositorio matriculaRepositorio,
                                   PeriodoAcademicoRepositorio periodoRepositorio,
                                   SeccionRepositorio seccionRepositorio,
                                   CredencialRepositorio credencialRepositorio,
                                   UsuarioRepositorio usuarioRepositorio,
                                   ServicioCredencial servicioCredencial,
                                   ServicioAuditoria auditoria,
                                   @Value("${sicaqr.fotos.directorio:fotos}") String directorioFotos) {
        this.estudianteRepositorio = estudianteRepositorio;
        this.apoderadoRepositorio = apoderadoRepositorio;
        this.vinculoRepositorio = vinculoRepositorio;
        this.matriculaRepositorio = matriculaRepositorio;
        this.periodoRepositorio = periodoRepositorio;
        this.seccionRepositorio = seccionRepositorio;
        this.credencialRepositorio = credencialRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.servicioCredencial = servicioCredencial;
        this.auditoria = auditoria;
        this.directorioFotos = Path.of(directorioFotos);
    }

    // =====================================================
    // CONSULTA
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public List<EstudianteAdminDto> listar(Long idSeccion) {
        Optional<PeriodoAcademico> periodo = periodoRepositorio.findByEstado("ACTIVO");
        return estudianteRepositorio.findAll().stream()
                .sorted(Comparator.comparing(Estudiante::getApellidos).thenComparing(Estudiante::getNombres))
                .map(e -> aDto(e, periodo.orElse(null)))
                .filter(d -> idSeccion == null || idSeccion.equals(d.idSeccion()))
                .toList();
    }

    // =====================================================
    // REGISTRO
    // =====================================================

    @Override
    @Transactional
    public EstudianteAdminDto registrar(EstudiantePeticion p, UsuarioSesion administrador, String ip) {
        validar(p);
        if (!p.consentimiento()) {
            throw new ReglaNegocioException("Falta el consentimiento firmado del apoderado. "
                    + "Sin él no se pueden registrar los datos del estudiante (Ley N.° 29733).");
        }
        String dni = p.dni().trim();
        if (estudianteRepositorio.existsByDni(dni)) {
            throw new ReglaNegocioException("Ya existe un estudiante con el DNI " + dni);
        }
        PeriodoAcademico periodo = periodoActivo();
        Seccion seccion = buscarSeccion(p.idSeccion());

        Estudiante estudiante = new Estudiante();
        estudiante.setCodigo(generarCodigo(periodo));
        copiarDatos(p, estudiante);
        estudianteRepositorio.save(estudiante);

        Apoderado apoderado = guardarApoderado(p);
        EstudianteApoderado vinculo = new EstudianteApoderado();
        vinculo.setEstudiante(estudiante);
        vinculo.setApoderado(apoderado);
        vinculo.setParentesco(StringUtils.left(p.parentesco().trim(), 30));
        vinculo.setEsPrincipal(true);
        vinculo.setConsentimientoEn(LocalDateTime.now());
        vinculo.setConsentimientoVersion(VERSION_CONSENTIMIENTO);
        vinculoRepositorio.save(vinculo);

        Matricula matricula = new Matricula();
        matricula.setEstudiante(estudiante);
        matricula.setSeccion(seccion);
        matricula.setPeriodo(periodo);
        matricula.setFechaMatricula(LocalDate.now());
        matricula.setEstado("ACTIVA");
        matriculaRepositorio.save(matricula);

        auditoria.registrar(administrador.idUsuario(), "INSERT", "estudiante", estudiante.getIdEstudiante(),
                Map.of("codigo", estudiante.getCodigo(), "seccion", Formato.seccion(seccion),
                        "consentimiento", VERSION_CONSENTIMIENTO), ip);

        // La credencial QR se emite en el mismo paso
        servicioCredencial.emitir(estudiante.getIdEstudiante(), administrador, ip);

        return aDto(estudiante, periodo);
    }

    @Override
    @Transactional
    public EstudianteAdminDto actualizar(Long idEstudiante, EstudiantePeticion p, UsuarioSesion administrador,
                                         String ip) {
        validar(p);
        Estudiante estudiante = buscar(idEstudiante);
        String dni = p.dni().trim();
        if (!dni.equals(estudiante.getDni()) && estudianteRepositorio.existsByDni(dni)) {
            throw new ReglaNegocioException("Ya existe un estudiante con el DNI " + dni);
        }
        copiarDatos(p, estudiante);
        estudianteRepositorio.save(estudiante);

        // Apoderado principal: si cambia el DNI, el nuevo pasa a ser el principal
        Apoderado apoderado = guardarApoderado(p);
        Optional<EstudianteApoderado> actual = vinculoRepositorio
                .findFirstByEstudianteAndEsPrincipalTrueAndActivoTrue(estudiante);
        if (actual.isEmpty() || !actual.get().getApoderado().getIdApoderado().equals(apoderado.getIdApoderado())) {
            if (!p.consentimiento()) {
                throw new ReglaNegocioException("El nuevo apoderado debe firmar el consentimiento de datos");
            }
            actual.ifPresent(v -> {
                v.setEsPrincipal(false);
                vinculoRepositorio.saveAndFlush(v);
            });
            EstudianteApoderado vinculo = vinculoRepositorio.findByEstudianteAndActivoTrue(estudiante).stream()
                    .filter(v -> v.getApoderado().getIdApoderado().equals(apoderado.getIdApoderado()))
                    .findFirst()
                    .orElseGet(EstudianteApoderado::new);
            vinculo.setEstudiante(estudiante);
            vinculo.setApoderado(apoderado);
            vinculo.setEsPrincipal(true);
            vinculo.setConsentimientoEn(LocalDateTime.now());
            vinculo.setConsentimientoVersion(VERSION_CONSENTIMIENTO);
            vinculo.setParentesco(StringUtils.left(p.parentesco().trim(), 30));
            vinculoRepositorio.save(vinculo);
        } else {
            actual.get().setParentesco(StringUtils.left(p.parentesco().trim(), 30));
            vinculoRepositorio.save(actual.get());
        }

        // Cambio de sección dentro del mismo año: se conserva la matrícula y su historial
        PeriodoAcademico periodo = periodoActivo();
        Optional<Matricula> matricula = matriculaRepositorio.findByEstudianteAndPeriodoAndEstado(
                estudiante, periodo, "ACTIVA");
        if (matricula.isPresent() && !matricula.get().getSeccion().getIdSeccion().equals(p.idSeccion())) {
            Seccion anterior = matricula.get().getSeccion();
            Seccion nueva = buscarSeccion(p.idSeccion());
            matricula.get().setSeccion(nueva);
            matriculaRepositorio.save(matricula.get());
            auditoria.registrar(administrador.idUsuario(), "UPDATE", "matricula", matricula.get().getIdMatricula(),
                    Map.of("seccion_anterior", Formato.seccion(anterior), "seccion_nueva", Formato.seccion(nueva)), ip);
        }

        auditoria.registrar(administrador.idUsuario(), "UPDATE", "estudiante", idEstudiante,
                Map.of("codigo", estudiante.getCodigo()), ip);
        return aDto(estudiante, periodo);
    }

    @Override
    @Transactional
    public EstudianteAdminDto retirar(Long idEstudiante, RetiroPeticion p, UsuarioSesion administrador, String ip) {
        if (p == null || !ESTADOS_RETIRO.contains(p.estado())) {
            throw new ReglaNegocioException("Indique si es retiro o traslado");
        }
        if (StringUtils.isBlank(p.motivo())) {
            throw new ReglaNegocioException("Indique el motivo");
        }
        Estudiante estudiante = buscar(idEstudiante);
        PeriodoAcademico periodo = periodoActivo();
        Matricula matricula = matriculaRepositorio.findByEstudianteAndPeriodoAndEstado(estudiante, periodo, "ACTIVA")
                .orElseThrow(() -> new ReglaNegocioException("El estudiante no tiene matrícula activa"));

        matricula.setEstado(p.estado());
        matriculaRepositorio.save(matricula);

        // La credencial deja de funcionar al instante
        Optional<Credencial> credencial = credencialRepositorio.findByEstudianteAndEstado(estudiante, "ACTIVA");
        credencial.ifPresent(c -> {
            c.setEstado("REVOCADA");
            c.setRevocadaEn(LocalDateTime.now());
            c.setMotivoRevocacion(StringUtils.left(("RETIRADA".equals(p.estado()) ? "Retiro: " : "Traslado: ")
                    + p.motivo().trim(), 200));
            c.setUsuarioRevocador(usuarioRepositorio.getReferenceById(administrador.idUsuario()));
            credencialRepositorio.save(c);
        });

        auditoria.registrar(administrador.idUsuario(), "UPDATE", "matricula", matricula.getIdMatricula(),
                Map.of("estado_nuevo", p.estado(), "motivo", StringUtils.left(p.motivo().trim(), 200)), ip);
        return aDto(estudiante, periodo);
    }

    // =====================================================
    // FOTO
    // =====================================================

    @Override
    @Transactional
    public void guardarFoto(Long idEstudiante, byte[] contenido, String tipo, UsuarioSesion administrador,
                            String ip) {
        Estudiante estudiante = buscar(idEstudiante);
        if (contenido == null || contenido.length == 0) {
            throw new ReglaNegocioException("Seleccione una imagen");
        }
        if (contenido.length > TAMANIO_MAXIMO_FOTO) {
            throw new ReglaNegocioException("La foto no debe superar los 2 MB");
        }
        String extension = extensionImagen(contenido);
        if (extension == null) {
            throw new ReglaNegocioException("La foto debe ser JPG o PNG");
        }
        try {
            Files.createDirectories(directorioFotos);
            String nombre = estudiante.getIdEstudiante() + "." + extension;
            Files.write(directorioFotos.resolve(nombre), contenido);
            if (StringUtils.isNotBlank(estudiante.getFotoUrl()) && !nombre.equals(estudiante.getFotoUrl())) {
                borrarArchivoFoto(estudiante.getFotoUrl());   // la anterior tenía otro formato (JPG / PNG)
            }
            estudiante.setFotoUrl(nombre);
            estudianteRepositorio.save(estudiante);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la foto", e);
        }
        auditoria.registrar(administrador.idUsuario(), "UPDATE", "estudiante", idEstudiante,
                Map.of("accion", "foto"), ip);
    }

    @Override
    @Transactional
    public void eliminarFoto(Long idEstudiante, UsuarioSesion administrador, String ip) {
        Estudiante estudiante = buscar(idEstudiante);
        if (StringUtils.isBlank(estudiante.getFotoUrl())) {
            throw new ReglaNegocioException("El estudiante no tiene foto");
        }
        borrarArchivoFoto(estudiante.getFotoUrl());
        estudiante.setFotoUrl(null);
        estudianteRepositorio.save(estudiante);
        auditoria.registrar(administrador.idUsuario(), "UPDATE", "estudiante", idEstudiante,
                Map.of("accion", "foto eliminada"), ip);
    }

    private void borrarArchivoFoto(String nombre) {
        try {
            Files.deleteIfExists(directorioFotos.resolve(Path.of(nombre).getFileName()));
        } catch (IOException e) {
            // Si el archivo no se puede borrar, igual deja de mostrarse: la ficha ya no lo apunta
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] leerFoto(Long idEstudiante) {
        Estudiante estudiante = buscar(idEstudiante);
        if (StringUtils.isBlank(estudiante.getFotoUrl())) {
            return null;
        }
        Path archivo = directorioFotos.resolve(Path.of(estudiante.getFotoUrl()).getFileName());
        try {
            return Files.exists(archivo) ? Files.readAllBytes(archivo) : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** Reconoce el formato por sus primeros bytes, no por el nombre del archivo. */
    static String extensionImagen(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) {
            return "jpg";
        }
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        return null;
    }

    // =====================================================
    // APOYO
    // =====================================================

    private void validar(EstudiantePeticion p) {
        if (p == null || StringUtils.isAnyBlank(p.dni(), p.nombres(), p.apellidos(), p.apoderadoDni(),
                p.apoderadoNombres(), p.apoderadoApellidos(), p.apoderadoTelefono(), p.parentesco())
                || p.fechaNacimiento() == null || p.idSeccion() == null) {
            throw new ReglaNegocioException("Complete los datos del estudiante, su sección y su apoderado");
        }
        if (!esDni(p.dni()) || !esDni(p.apoderadoDni())) {
            throw new ReglaNegocioException("El DNI debe tener 8 dígitos");
        }
        if (!p.apoderadoTelefono().trim().matches("9\\d{8}")) {
            throw new ReglaNegocioException("El celular del apoderado debe tener 9 dígitos y empezar con 9");
        }
        if (p.fechaNacimiento().isAfter(LocalDate.now().minusYears(2))) {
            throw new ReglaNegocioException("La fecha de nacimiento no es válida");
        }
    }

    private static boolean esDni(String dni) {
        String limpio = StringUtils.trimToEmpty(dni);
        return limpio.length() == 8 && StringUtils.isNumeric(limpio);
    }

    private void copiarDatos(EstudiantePeticion p, Estudiante e) {
        e.setDni(p.dni().trim());
        e.setNombres(StringUtils.left(p.nombres().trim(), 80));
        e.setApellidos(StringUtils.left(p.apellidos().trim(), 100));
        e.setFechaNacimiento(p.fechaNacimiento());
    }

    /** Reutiliza al apoderado si ya está registrado (hermanos) y actualiza su celular. */
    private Apoderado guardarApoderado(EstudiantePeticion p) {
        Apoderado apoderado = apoderadoRepositorio.findByDni(p.apoderadoDni().trim()).orElseGet(Apoderado::new);
        apoderado.setDni(p.apoderadoDni().trim());
        apoderado.setNombres(StringUtils.left(p.apoderadoNombres().trim(), 80));
        apoderado.setApellidos(StringUtils.left(p.apoderadoApellidos().trim(), 100));
        apoderado.setTelefono(p.apoderadoTelefono().trim());
        apoderado.setCanalPreferido("WHATSAPP");
        return apoderadoRepositorio.save(apoderado);
    }

    private String generarCodigo(PeriodoAcademico periodo) {
        String prefijo = "EST-" + periodo.getAnio() + "-";
        long siguiente = estudianteRepositorio.countByCodigoStartingWith(prefijo) + 1;
        return prefijo + String.format("%04d", siguiente);
    }

    private PeriodoAcademico periodoActivo() {
        return periodoRepositorio.findByEstado("ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("No hay un año escolar activo"));
    }

    private Seccion buscarSeccion(Long idSeccion) {
        return seccionRepositorio.findById(idSeccion)
                .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                .orElseThrow(() -> new ReglaNegocioException("La sección no existe"));
    }

    private Estudiante buscar(Long idEstudiante) {
        return estudianteRepositorio.findById(idEstudiante)
                .orElseThrow(() -> new ReglaNegocioException("El estudiante no existe"));
    }

    private EstudianteAdminDto aDto(Estudiante e, PeriodoAcademico periodo) {
        Optional<Matricula> matricula = periodo == null ? Optional.empty()
                : matriculaRepositorio.findByEstudianteAndPeriodo(e, periodo);
        Optional<EstudianteApoderado> vinculo = vinculoRepositorio.findFirstByEstudianteAndEsPrincipalTrueAndActivoTrue(e);
        Optional<Apoderado> apoderado = vinculo.map(EstudianteApoderado::getApoderado);
        String credencial = credencialRepositorio.findByEstudianteAndEstado(e, "ACTIVA").isPresent()
                ? "ACTIVA" : "SIN CREDENCIAL";

        return new EstudianteAdminDto(
                e.getIdEstudiante(),
                e.getCodigo(),
                e.getDni(),
                e.getNombres(),
                e.getApellidos(),
                e.getFechaNacimiento(),
                StringUtils.isNotBlank(e.getFotoUrl()),
                matricula.map(Matricula::getIdMatricula).orElse(null),
                matricula.map(m -> m.getSeccion().getIdSeccion()).orElse(null),
                matricula.map(m -> Formato.seccion(m.getSeccion())).orElse("Sin matrícula"),
                matricula.map(Matricula::getEstado).orElse(null),
                apoderado.map(Apoderado::getDni).orElse(null),
                apoderado.map(Apoderado::getNombres).orElse(null),
                apoderado.map(Apoderado::getApellidos).orElse(null),
                apoderado.map(Apoderado::getTelefono).orElse(null),
                vinculo.map(EstudianteApoderado::getParentesco).orElse(null),
                vinculo.map(EstudianteApoderado::getConsentimientoEn).orElse(null),
                credencial);
    }
}
