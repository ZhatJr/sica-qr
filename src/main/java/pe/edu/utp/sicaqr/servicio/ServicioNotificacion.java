package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.sicaqr.dto.EstadoEnvioDto;
import pe.edu.utp.sicaqr.modelo.Alerta;
import pe.edu.utp.sicaqr.modelo.Apoderado;
import pe.edu.utp.sicaqr.modelo.Estudiante;
import pe.edu.utp.sicaqr.modelo.EstudianteApoderado;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.EstudianteApoderadoRepositorio;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Avisos al apoderado por WhatsApp (RF-09).
 * El sistema prepara el mensaje. Con la Cloud API de Meta configurada, sale solo
 * (ServicioEnvioAutomatico); sin ella, el auxiliar lo envía desde el celular del colegio
 * con un enlace de WhatsApp y marca el resultado.
 */
@Service
public class ServicioNotificacion {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String ENVIADA = "ENVIADA";
    public static final String FALLIDA = "FALLIDA";
    public static final String ANULADA = "ANULADA";

    private static final String INSTITUCION = "I.E. N.° 14762";

    private final NotificacionRepositorio notificacionRepositorio;
    private final EstudianteApoderadoRepositorio estudianteApoderadoRepositorio;
    private final ConfiguracionWhatsApp whatsApp;

    public ServicioNotificacion(NotificacionRepositorio notificacionRepositorio,
                                EstudianteApoderadoRepositorio estudianteApoderadoRepositorio,
                                ConfiguracionWhatsApp whatsApp) {
        this.notificacionRepositorio = notificacionRepositorio;
        this.estudianteApoderadoRepositorio = estudianteApoderadoRepositorio;
        this.whatsApp = whatsApp;
    }

    /**
     * Aviso de un ingreso recién registrado (QR o DNI). Con el envío automático activo también
     * se avisa el ingreso puntual del día; en modo manual solo tardanzas e inasistencias,
     * para no llenar la cola del auxiliar.
     */
    @Transactional
    public void prepararPorIngreso(RegistroAsistencia registro) {
        if (!ClasificadorAsistencia.PUNTUAL.equals(registro.getEstado())) {
            prepararPorRegistro(registro);
            return;
        }
        if (!whatsApp.avisaIngresoPuntual() || !LocalDate.now().equals(registro.getFechaAsistencia())) {
            return;
        }
        Estudiante estudiante = registro.getMatricula().getEstudiante();
        destinatario(estudiante).ifPresent(apoderado -> {
            String mensaje = INSTITUCION + ": " + estudiante.getNombres() + " ingresó a la institución "
                    + cuando(registro.getFechaAsistencia()) + " a las "
                    + Formato.hora(registro.getCapturadoEn()) + ".";
            Notificacion aviso = nuevoAviso(apoderado, ClasificadorAsistencia.PUNTUAL, mensaje);
            aviso.setRegistro(registro);
            notificacionRepositorio.save(aviso);
        });
    }

    /** «hoy 03/12/2026» o, si el aviso es de otro día (cierre manual), «el 01/12/2026». */
    static String cuando(LocalDate fecha) {
        return (LocalDate.now().equals(fecha) ? "hoy " : "el ") + Formato.fecha(fecha);
    }

    /**
     * Celular al que se envía el aviso: el actual del apoderado (si se corrigió en Estudiantes,
     * el reintento ya sale al número nuevo) o, en una demostración, el celular de prueba,
     * también cuando se envía a mano. Así ningún aviso de prueba llega a otro número.
     */
    public String celularParaEnviar(Notificacion aviso) {
        if (whatsApp.modoDemostracion()) {
            return whatsApp.numeroDemo();
        }
        String telefono = aviso.getApoderado().getTelefono();
        return telefono == null || telefono.isBlank() ? aviso.getDestino() : telefono;
    }

    /** Cómo salen los avisos: automático o manual, y si es una demostración. */
    public EstadoEnvioDto estadoEnvio() {
        return new EstadoEnvioDto(whatsApp.automatico(), whatsApp.modoDemostracion() ? whatsApp.numeroDemo() : null,
                !whatsApp.plantilla().isEmpty(), whatsApp.avisaIngresoPuntual());
    }

    /** Prepara el aviso de una tardanza o una inasistencia. */
    @Transactional
    public void prepararPorRegistro(RegistroAsistencia registro) {
        String estado = registro.getEstado();
        if (!ClasificadorAsistencia.TARDANZA.equals(estado) && !ClasificadorAsistencia.INASISTENCIA.equals(estado)) {
            return;
        }

        Estudiante estudiante = registro.getMatricula().getEstudiante();
        destinatario(estudiante).ifPresent(apoderado -> {
            String mensaje;
            if (ClasificadorAsistencia.TARDANZA.equals(estado)) {
                mensaje = INSTITUCION + ": " + estudiante.getNombres() + " ingresó con tardanza "
                        + cuando(registro.getFechaAsistencia()) + " a las "
                        + Formato.hora(registro.getCapturadoEn()) + ".";
            } else if (registro.getIngresoTardioEn() != null) {
                // Vino, pero después de la hora de corte
                mensaje = INSTITUCION + ": " + estudiante.getNombres() + " ingresó "
                        + cuando(registro.getFechaAsistencia()) + " a las "
                        + Formato.hora(registro.getIngresoTardioEn())
                        + ", después de la hora de corte, por lo que queda como inasistencia. "
                        + "Si hubo un motivo justificado, acérquese a la dirección.";
            } else {
                mensaje = INSTITUCION + ": " + estudiante.getNombres() + " no registró su ingreso "
                        + cuando(registro.getFechaAsistencia())
                        + ". Si faltó por un motivo justificado, acérquese a la dirección.";
            }

            Notificacion aviso = nuevoAviso(apoderado, estado, mensaje);
            aviso.setRegistro(registro);
            notificacionRepositorio.save(aviso);
        });
    }

    /** Prepara el aviso de una alerta preventiva o crítica. */
    @Transactional
    public void prepararPorAlerta(Alerta alerta) {
        Estudiante estudiante = alerta.getMatricula().getEstudiante();
        destinatario(estudiante).ifPresent(apoderado -> {
            String tipo = "TARDANZAS".equals(alerta.getTipo()) ? "tardanzas" : "inasistencias";
            String mensaje = INSTITUCION + ": " + estudiante.getNombres() + " acumula "
                    + alerta.getCantidadAcumulada() + " " + tipo + " sin justificar en el mes. "
                    + "Por favor, acérquese a la institución para conversar con el tutor.";

            Notificacion aviso = nuevoAviso(apoderado, "ALERTA", mensaje);
            aviso.setAlerta(alerta);
            notificacionRepositorio.save(aviso);
        });
    }

    /**
     * Anula los avisos aún no enviados de un registro. Se usa cuando una inasistencia
     * automática cambia: llegó una lectura de la cola sin conexión o el estudiante
     * llegó después del corte (el aviso nuevo dice la hora en que ingresó).
     */
    @Transactional
    public void anularPendientes(RegistroAsistencia registro) {
        notificacionRepositorio.findByRegistroAndEstado(registro, PENDIENTE).forEach(n -> {
            n.setEstado(ANULADA);
            n.setDetalleError("El registro de asistencia se corrigió antes del envío");
            notificacionRepositorio.save(n);
        });
    }

    /** Número con el código de Perú (51) delante, solo dígitos, como lo piden WhatsApp y Meta. */
    public static String numeroInternacional(String telefono) {
        String numero = telefono == null ? "" : telefono.replaceAll("\\D", "");
        return numero.length() == 9 ? "51" + numero : numero;
    }

    /** Celular peruano de 9 dígitos que empieza en 9, con o sin el código 51 delante. */
    public static boolean celularValido(String telefono) {
        String numero = telefono == null ? "" : telefono.replaceAll("\\D", "");
        if (numero.length() == 11 && numero.startsWith("51")) {
            numero = numero.substring(2);
        }
        return numero.length() == 9 && numero.startsWith("9");
    }

    /**
     * Enlace que abre WhatsApp con el mensaje listo para enviar.
     * El número se completa con el código de Perú (51) si tiene 9 dígitos.
     */
    public static String enlaceWhatsApp(String telefono, String mensaje) {
        String numero = numeroInternacional(telefono);
        String texto = URLEncoder.encode(mensaje, StandardCharsets.UTF_8).replace("+", "%20");
        return "https://wa.me/" + numero + "?text=" + texto;
    }

    private Optional<Apoderado> destinatario(Estudiante estudiante) {
        return estudianteApoderadoRepositorio.findFirstByEstudianteAndEsPrincipalTrueAndActivoTrue(estudiante)
                .filter(EstudianteApoderado::getRecibeNotificaciones)
                .map(EstudianteApoderado::getApoderado);
    }

    private Notificacion nuevoAviso(Apoderado apoderado, String tipo, String mensaje) {
        Notificacion aviso = new Notificacion();
        aviso.setApoderado(apoderado);
        aviso.setTipo(tipo);
        aviso.setCanal("WHATSAPP");
        aviso.setDestino(apoderado.getTelefono());
        aviso.setMensaje(mensaje);
        aviso.setEstado(PENDIENTE);
        return aviso;
    }
}
