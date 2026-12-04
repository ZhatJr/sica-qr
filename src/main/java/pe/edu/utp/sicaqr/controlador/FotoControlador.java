package pe.edu.utp.sicaqr.controlador;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.sicaqr.servicio.ServicioEstudiantes;

/**
 * Foto del estudiante. Se muestra al auxiliar al escanear el QR para confirmar que la
 * credencial es de quien la porta; el QR no contiene la foto ni otros datos personales.
 * Acceso: ADMINISTRADOR y AUXILIAR.
 */
@RestController
public class FotoControlador {

    private final ServicioEstudiantes servicioEstudiantes;

    public FotoControlador(ServicioEstudiantes servicioEstudiantes) {
        this.servicioEstudiantes = servicioEstudiantes;
    }

    /** GET /api/estudiantes/4/foto */
    @GetMapping("/api/estudiantes/{id}/foto")
    public ResponseEntity<byte[]> foto(@PathVariable Long id) {
        byte[] foto = servicioEstudiantes.leerFoto(id);
        if (foto == null) {
            return ResponseEntity.notFound().build();
        }
        MediaType tipo = (foto.length > 1 && (foto[0] & 0xFF) == 0x89) ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok()
                .contentType(tipo)
                .cacheControl(CacheControl.noStore())
                .body(foto);
    }
}
