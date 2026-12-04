package pe.edu.utp.sicaqr.dto;

import java.util.List;

/** Matricula en el año nuevo, en la sección de destino, a los estudiantes seleccionados. */
public record PromocionPeticion(Long idSeccionDestino, List<Long> idsEstudiantes) {
}
