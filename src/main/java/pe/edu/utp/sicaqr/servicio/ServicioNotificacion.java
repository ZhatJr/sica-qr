package pe.edu.utp.sicaqr.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import java.util.Optional;

/**
 * Avisos al apoderado por WhatsApp (RF-06).
 * El sistema prepara el mensaje y el auxiliar lo envía desde el celular del colegio
 * con un enlace de WhatsApp; no se usa un servicio de envío automático.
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

    public ServicioNotificacion(NotificacionRepositorio notificacionRepositorio,
                                EstudianteApoderadoRepositorio estudianteApoderadoRepositorio) {
        this.notificacionRepositorio = notificacionRepositorio;
        this.estudianteApoderadoRepositorio = estudianteApoderadoRepositorio;
    }

    /** Prepara el aviso de una tardanza o una inasistencia. Los ingresos puntuales no generan aviso. */
    @Transactional
    public void prepararPorRegistro(RegistroAsistencia registro) {
        String estado = registro.getEstado();
        if (!ClasificadorAsistencia.TARDANZA.equals(estado) && !ClasificadorAsistencia.INASISTENCIA.equals(estado)) {
            return;
        }

        Estudiante estudiante = registro.getMatricula().getEstudiante();
        destinatario(estudiante).ifPresent(apoderado -> {
            String mensaje = ClasificadorAsistencia.TARDANZA.equals(estado)
                    ? INSTITUCION + ": " + estudiante.getNombres() + " ingresó con tardanza hoy "
                        + Formato.fecha(registro.getFechaAsistencia()) + " a las "
                        + Formato.hora(registro.getCapturadoEn()) + "."
                    : INSTITUCION + ": " + estudiante.getNombres() + " no registró su ingreso hoy "
                        + Formato.fecha(registro.getFechaAsistencia())
                        + ". Si faltó por un motivo justificado, acérquese a la dirección.";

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
     * automática se reemplaza por una lectura que llegó tarde desde la cola sin conexión.
     */
    @Transactional
    public void anularPendientes(RegistroAsistencia registro) {
        notificacionRepositorio.findByRegistroAndEstado(registro, PENDIENTE).forEach(n -> {
            n.setEstado(ANULADA);
            n.setDetalleError("El registro de asistencia se corrigió antes del envío");
            notificacionRepositorio.save(n);
        });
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
        String numero = telefono == null ? "" : telefono.replaceAll("\\D", "");
        if (numero.length() == 9) {
            numero = "51" + numero;
        }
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
