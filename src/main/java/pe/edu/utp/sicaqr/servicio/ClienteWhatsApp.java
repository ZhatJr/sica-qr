package pe.edu.utp.sicaqr.servicio;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Envía un mensaje por la Cloud API de WhatsApp (Meta).
 * POST {url}/{numero-id}/messages con el token en la cabecera Authorization.
 * Con plantilla aprobada se envía la plantilla; sin plantilla, texto libre
 * (Meta solo lo acepta si el destinatario escribió al número en las últimas 24 horas).
 */
@Component
public class ClienteWhatsApp {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PREFIJO = "I.E. N.° 14762: ";

    private final ConfiguracionWhatsApp configuracion;
    private final RestClient http;

    public ClienteWhatsApp(ConfiguracionWhatsApp configuracion) {
        this.configuracion = configuracion;
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    /** Resultado del intento: enviado, rechazado por Meta (con el motivo) o para reintentar luego. */
    public record Resultado(boolean enviado, boolean reintentar, String detalle) {
        static Resultado ok() {
            return new Resultado(true, false, null);
        }
        static Resultado fallo(String detalle) {
            return new Resultado(false, false, detalle);
        }
        static Resultado luego(String detalle) {
            return new Resultado(false, true, detalle);
        }
    }

    /** Envía el mensaje al celular indicado (9 dígitos o con el 51 delante). */
    public Resultado enviar(String celular, String mensaje) {
        String cuerpo;
        try {
            cuerpo = JSON.writeValueAsString(configuracion.plantilla().isEmpty()
                    ? cuerpoTexto(ServicioNotificacion.numeroInternacional(celular), mensaje)
                    : cuerpoPlantilla(ServicioNotificacion.numeroInternacional(celular), configuracion.plantilla(),
                            configuracion.idioma(), mensaje));
        } catch (IOException e) {
            return Resultado.fallo("No se pudo preparar el mensaje");
        }
        try {
            return http.post()
                    .uri(configuracion.url() + "/" + configuracion.numeroId() + "/messages")
                    .header("Authorization", "Bearer " + configuracion.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo.getBytes(StandardCharsets.UTF_8))
                    .exchange((peticion, respuesta) -> {
                        String texto = new String(respuesta.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        return respuesta.getStatusCode().is2xxSuccessful()
                                ? Resultado.ok()
                                : interpretarError(respuesta.getStatusCode().value(), texto);
                    });
        } catch (RestClientException e) {
            return Resultado.luego("Sin conexión con Meta: " + StringUtils.abbreviate(e.getMessage(), 120));
        }
    }

    /** Mensaje de texto libre. */
    static Map<String, Object> cuerpoTexto(String numero, String mensaje) {
        return Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                "to", numero,
                "type", "text",
                "text", Map.of("preview_url", false, "body", mensaje));
    }

    /**
     * Plantilla aprobada con una sola variable: el aviso sin el nombre de la institución,
     * que ya está escrito en la plantilla. Ej.: «Luciana ingresó con tardanza hoy 03/12/2026 a las 07:52.»
     */
    static Map<String, Object> cuerpoPlantilla(String numero, String plantilla, String idioma, String mensaje) {
        String variable = StringUtils.removeStart(mensaje, PREFIJO).replaceAll("\\s+", " ").trim();
        return Map.of(
                "messaging_product", "whatsapp",
                "to", numero,
                "type", "template",
                "template", Map.of(
                        "name", plantilla,
                        "language", Map.of("code", idioma),
                        "components", List.of(Map.of(
                                "type", "body",
                                "parameters", List.of(Map.of("type", "text", "text", variable))))));
    }

    /** Traduce el error de Meta a un motivo que entienda el personal del colegio. */
    static Resultado interpretarError(int estadoHttp, String cuerpo) {
        int codigo = 0;
        String mensaje = "";
        try {
            JsonNode error = JSON.readTree(cuerpo).path("error");
            codigo = error.path("code").asInt(0);
            mensaje = error.path("message").asText("");
        } catch (IOException | RuntimeException e) {
            // respuesta sin JSON: se usa solo el estado HTTP
        }
        return switch (codigo) {
            case 130429, 131056, 4, 80007 ->
                    Resultado.luego("Meta pidió esperar un momento (límite de envíos)");
            case 190 -> Resultado.fallo("El token de Meta venció o no es válido: genere uno nuevo "
                    + "y reinicie la aplicación");
            case 131030 -> Resultado.fallo("El número no está en la lista de destinatarios de prueba de Meta");
            case 131047 -> Resultado.fallo("Pasaron más de 24 horas desde que ese número le escribió al del "
                    + "colegio: envíele un «hola» desde ese WhatsApp o use una plantilla aprobada");
            case 132000, 132001, 132012 -> Resultado.fallo("La plantilla no existe, no está aprobada o no "
                    + "coincide con el mensaje: revise el nombre y el idioma en Meta");
            case 131026 -> Resultado.fallo("WhatsApp no pudo entregar el mensaje a ese número");
            default -> estadoHttp == 401
                    ? Resultado.fallo("El token de Meta venció o no es válido: genere uno nuevo y reinicie la aplicación")
                    : estadoHttp >= 500
                    ? Resultado.luego("Meta no respondió bien (HTTP " + estadoHttp + ")")
                    : Resultado.fallo(StringUtils.abbreviate("Meta rechazó el envío"
                            + (codigo > 0 ? " (código " + codigo + ")" : " (HTTP " + estadoHttp + ")")
                            + (mensaje.isEmpty() ? "" : ": " + mensaje), 250));
        };
    }
}
