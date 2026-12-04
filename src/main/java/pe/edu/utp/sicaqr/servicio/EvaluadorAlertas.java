package pe.edu.utp.sicaqr.servicio;

import java.util.ArrayList;
import java.util.List;

/**
 * Niveles de alerta por acumulación en el mes (RF-08).
 * Se cuentan solo las tardanzas e inasistencias sin justificación aprobada.
 * Con el umbral base de 3:
 * <ul>
 *   <li>tardanzas: 3 informativa, 5 preventiva, 6 crítica;</li>
 *   <li>inasistencias: 3 preventiva, 5 crítica, o crítica con 3 seguidas.</li>
 * </ul>
 */
public final class EvaluadorAlertas {

    public static final String INFORMATIVA = "INFORMATIVA";
    public static final String PREVENTIVA = "PREVENTIVA";
    public static final String CRITICA = "CRITICA";

    private EvaluadorAlertas() {
    }

    /** Niveles alcanzados por las tardanzas del mes, de menor a mayor. */
    public static List<String> nivelesTardanzas(int cantidad, int umbral) {
        List<String> niveles = new ArrayList<>();
        if (cantidad >= umbral) niveles.add(INFORMATIVA);
        if (cantidad >= umbral + 2) niveles.add(PREVENTIVA);
        if (cantidad >= umbral * 2) niveles.add(CRITICA);
        return niveles;
    }

    /**
     * Niveles alcanzados por las inasistencias del mes, de menor a mayor.
     *
     * @param cantidad inasistencias sin justificar en el mes
     * @param seguidas mayor cantidad de inasistencias consecutivas en el mes
     * @param umbral   umbral base de la configuración
     */
    public static List<String> nivelesInasistencias(int cantidad, int seguidas, int umbral) {
        List<String> niveles = new ArrayList<>();
        if (cantidad >= umbral) niveles.add(PREVENTIVA);
        if (cantidad >= umbral + 2 || seguidas >= umbral) niveles.add(CRITICA);
        return niveles;
    }

    /**
     * Mayor racha de inasistencias consecutivas.
     *
     * @param faltasEnOrden por cada día de clases del mes, en orden: true si faltó sin justificar
     */
    public static int rachaMaxima(List<Boolean> faltasEnOrden) {
        int maxima = 0;
        int actual = 0;
        for (Boolean falta : faltasEnOrden) {
            actual = Boolean.TRUE.equals(falta) ? actual + 1 : 0;
            maxima = Math.max(maxima, actual);
        }
        return maxima;
    }
}
