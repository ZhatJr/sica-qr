package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.edu.utp.sicaqr.modelo.Apoderado;
import pe.edu.utp.sicaqr.modelo.Notificacion;
import pe.edu.utp.sicaqr.modelo.RegistroAsistencia;
import pe.edu.utp.sicaqr.repositorio.NotificacionRepositorio;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas del envío automático de avisos por WhatsApp (RF-09) con dobles de prueba:
 * Meta se simula con el cliente de WhatsApp, así no se envía ningún mensaje real.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ServicioEnvioAutomaticoTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 3, 8, 0);

    @Mock private NotificacionRepositorio notificacionRepositorio;
    @Mock private ClienteWhatsApp cliente;

    private ServicioEnvioAutomatico servicio(String token, String numeroDemo) {
        ConfiguracionWhatsApp configuracion = new ConfiguracionWhatsApp(token, "123456789", numeroDemo, "", "es",
                "https://graph.facebook.com/v25.0", null);
        return new ServicioEnvioAutomatico(notificacionRepositorio, configuracion, cliente);
    }

    private void cola(Notificacion... avisos) {
        when(notificacionRepositorio.findByEstadoAndCreadaEnGreaterThanEqualOrderByCreadaEnAsc(
                eq(ServicioNotificacion.PENDIENTE), any())).thenReturn(List.of(avisos));
    }

    @Test
    @DisplayName("Sin token de Meta (modo manual) no se envía nada")
    void modoManual() {
        cola(aviso("QR", "951234501"));

        assertEquals(0, servicio("", "").enviarPendientes(AHORA));
        verify(cliente, never()).enviar(anyString(), anyString());
    }

    @Test
    @DisplayName("Envía el aviso de hoy al celular del apoderado; el de una falta de otro día espera en la cola")
    void enviaYMarca() {
        Notificacion aviso = aviso("QR", "951234501");
        Notificacion deOtroDia = aviso("AUTOMATICO", "951234502");
        deOtroDia.getRegistro().setFechaAsistencia(AHORA.toLocalDate().minusDays(2));
        cola(aviso, deOtroDia);
        when(cliente.enviar(anyString(), anyString())).thenReturn(ClienteWhatsApp.Resultado.ok());

        assertEquals(1, servicio("TOKEN", "").enviarPendientes(AHORA));

        verify(cliente).enviar("951234501", aviso.getMensaje());
        verify(cliente, never()).enviar(eq("951234502"), anyString());
        assertEquals(ServicioNotificacion.PENDIENTE, deOtroDia.getEstado());
        assertEquals(ServicioNotificacion.ENVIADA, aviso.getEstado());
        assertEquals(1, aviso.getNumeroIntentos());
        assertNotNull(aviso.getEnviadaEn());
        verify(notificacionRepositorio).save(aviso);
    }

    @Test
    @DisplayName("Demostración: todo va al celular de prueba; las inasistencias del cierre no salen solas")
    void modoDemostracion() {
        Notificacion escaneo = aviso("QR", "951234501");
        Notificacion delCierre = aviso("AUTOMATICO", "951234502");
        Notificacion llegoDespuesDelCorte = aviso("AUTOMATICO", "951234503");
        llegoDespuesDelCorte.getRegistro().setIngresoTardioEn(AHORA.minusMinutes(2));
        cola(escaneo, delCierre, llegoDespuesDelCorte);
        when(cliente.enviar(anyString(), anyString())).thenReturn(ClienteWhatsApp.Resultado.ok());

        assertEquals(2, servicio("TOKEN", "987 000 111").enviarPendientes(AHORA));

        verify(cliente, times(2)).enviar(eq("987 000 111"), anyString());
        assertEquals("987 000 111", escaneo.getDestino());
        assertEquals(ServicioNotificacion.PENDIENTE, delCierre.getEstado());
    }

    @Test
    @DisplayName("Si Meta lo rechaza queda fallido con el motivo; sin conexión sigue pendiente")
    void rechazoYSinConexion() {
        Notificacion rechazado = aviso("QR", "951234501");
        Notificacion sinRed = aviso("QR", "951234502");
        cola(rechazado, sinRed);
        when(cliente.enviar(eq("951234501"), anyString()))
                .thenReturn(ClienteWhatsApp.Resultado.fallo("El número no está en la lista de destinatarios"));
        when(cliente.enviar(eq("951234502"), anyString()))
                .thenReturn(ClienteWhatsApp.Resultado.luego("Sin conexión con Meta"));

        assertEquals(0, servicio("TOKEN", "").enviarPendientes(AHORA));

        assertEquals(ServicioNotificacion.FALLIDA, rechazado.getEstado());
        assertTrue(rechazado.getDetalleError().contains("lista de destinatarios"));
        assertEquals(ServicioNotificacion.PENDIENTE, sinRed.getEstado());
        assertEquals(0, sinRed.getNumeroIntentos());
        verify(notificacionRepositorio, never()).save(sinRed);
    }

    @Test
    @DisplayName("Errores de Meta: el límite de envíos se reintenta; el token vencido y las 24 h, no")
    void erroresDeMeta() {
        assertTrue(ClienteWhatsApp.interpretarError(400, "{\"error\":{\"code\":131056}}").reintentar());
        assertTrue(ClienteWhatsApp.interpretarError(503, "sin JSON").reintentar());

        ClienteWhatsApp.Resultado token = ClienteWhatsApp.interpretarError(401, "{\"error\":{\"code\":190}}");
        assertFalse(token.reintentar());
        assertTrue(token.detalle().contains("token"));

        ClienteWhatsApp.Resultado ventana = ClienteWhatsApp.interpretarError(400, "{\"error\":{\"code\":131047}}");
        assertFalse(ventana.enviado());
        assertTrue(ventana.detalle().contains("24 horas"));
    }

    private static Notificacion aviso(String metodo, String celular) {
        Apoderado apoderado = new Apoderado();
        apoderado.setTelefono(celular);
        RegistroAsistencia registro = new RegistroAsistencia();
        registro.setMetodoRegistro(metodo);
        registro.setFechaAsistencia(AHORA.toLocalDate());
        Notificacion aviso = new Notificacion();
        aviso.setApoderado(apoderado);
        aviso.setRegistro(registro);
        aviso.setTipo("TARDANZA");
        aviso.setDestino(celular);
        aviso.setMensaje("I.E. N.° 14762: Luciana ingresó con tardanza hoy 03/12/2026 a las 07:52.");
        aviso.setEstado(ServicioNotificacion.PENDIENTE);
        aviso.setNumeroIntentos(0);
        aviso.setCreadaEn(AHORA.minusMinutes(1));
        return aviso;
    }
}
