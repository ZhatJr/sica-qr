package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pruebas unitarias de {@link EvaluadorAlertas} (RF-08) con el umbral base de 3.
 * Cada fila es un caso de la tabla de decisión: cantidad del mes y nivel más alto esperado.
 */
class EvaluadorAlertasTest {

    private static final int UMBRAL = 3;

    private static String nivelMaximo(List<String> niveles) {
        return niveles.isEmpty() ? "NINGUNO" : niveles.get(niveles.size() - 1);
    }

    @ParameterizedTest(name = "{0} tardanzas en el mes -> {1}")
    @CsvSource({
            "0, NINGUNO",
            "2, NINGUNO",
            "3, INFORMATIVA",
            "4, INFORMATIVA",
            "5, PREVENTIVA",
            "6, CRITICA",
            "9, CRITICA"
    })
    @DisplayName("Niveles por tardanzas")
    void nivelesPorTardanzas(int cantidad, String esperado) {
        assertEquals(esperado, nivelMaximo(EvaluadorAlertas.nivelesTardanzas(cantidad, UMBRAL)));
    }

    @ParameterizedTest(name = "{0} inasistencias, {1} seguidas -> {2}")
    @CsvSource({
            "2, 1, NINGUNO",
            "3, 1, PREVENTIVA",
            "4, 2, PREVENTIVA",
            "5, 1, CRITICA",
            "3, 3, CRITICA"
    })
    @DisplayName("Niveles por inasistencias")
    void nivelesPorInasistencias(int cantidad, int seguidas, String esperado) {
        assertEquals(esperado, nivelMaximo(EvaluadorAlertas.nivelesInasistencias(cantidad, seguidas, UMBRAL)));
    }

    @Test
    @DisplayName("Con 6 tardanzas se alcanzan los tres niveles, en orden")
    void seAlcanzanTodosLosNivelesEnOrden() {
        assertEquals(List.of("INFORMATIVA", "PREVENTIVA", "CRITICA"), EvaluadorAlertas.nivelesTardanzas(6, UMBRAL));
    }

    @Test
    @DisplayName("La racha cuenta solo días seguidos sin venir")
    void rachaMaxima() {
        assertEquals(3, EvaluadorAlertas.rachaMaxima(List.of(true, false, true, true, true, false, true)));
        assertEquals(0, EvaluadorAlertas.rachaMaxima(List.of(false, false)));
        assertEquals(0, EvaluadorAlertas.rachaMaxima(List.of()));
    }
}
