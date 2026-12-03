package pe.edu.utp.sicaqr.seguridad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import pe.edu.utp.sicaqr.dto.MensajeError;

/**
 * Traduce las excepciones a respuestas JSON con su código HTTP.
 * Los errores no controlados devuelven un mensaje genérico; el detalle
 * técnico solo se registra en el log.
 */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<MensajeError> reglaNegocio(ReglaNegocioException e) {
        return responder(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(NoAutenticadoException.class)
    public ResponseEntity<MensajeError> noAutenticado(NoAutenticadoException e) {
        return responder(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<MensajeError> accesoDenegado(AccesoDenegadoException e) {
        return responder(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<MensajeError> datosInvalidos(Exception e) {
        return responder(HttpStatus.BAD_REQUEST, "Los datos enviados no tienen el formato correcto");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<MensajeError> archivoGrande(MaxUploadSizeExceededException e) {
        return responder(HttpStatus.BAD_REQUEST, "El archivo es demasiado grande: la foto no debe superar los 2 MB y el documento, los 5 MB");
    }

    /** Dos operaciones a la vez sobre el mismo dato (por ejemplo, dos tutores para una sección). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<MensajeError> conflicto(DataIntegrityViolationException e) {
        log.warn("Restricción de la base de datos: {}", e.getMostSpecificCause().getMessage());
        return responder(HttpStatus.CONFLICT, "La operación entra en conflicto con un dato ya registrado");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<MensajeError> inesperado(Exception e) {
        // Errores de Spring (404, 405...) conservan su código original
        if (e instanceof ErrorResponse respuesta) {
            HttpStatus estado = HttpStatus.valueOf(respuesta.getStatusCode().value());
            return responder(estado, estado.getReasonPhrase());
        }
        log.error("Error inesperado", e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrió un error en el servidor. Intente nuevamente.");
    }

    private ResponseEntity<MensajeError> responder(HttpStatus estado, String mensaje) {
        return ResponseEntity.status(estado).body(new MensajeError(estado.value(), mensaje));
    }
}
