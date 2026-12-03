package pe.edu.utp.sicaqr.dto;

/**
 * Un indicador (KPI) del panel de monitoreo.
 *
 * @param codigo    identificador corto, por ejemplo "KPI-03"
 * @param categoria RENDIMIENTO, SALUD o SERVICIO
 * @param nombre    nombre del indicador
 * @param valor     valor medido, ya formateado (por ejemplo "184 ms")
 * @param meta      valor esperado (por ejemplo "≤ 1000 ms")
 * @param estado    OK, ALERTA o INFO (indicador informativo, sin meta)
 */
public record IndicadorDto(String codigo, String categoria, String nombre, String valor, String meta, String estado) {
}
