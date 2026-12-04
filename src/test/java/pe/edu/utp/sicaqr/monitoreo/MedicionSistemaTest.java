package pe.edu.utp.sicaqr.monitoreo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prueba «Monitorear memoria»: las lecturas de recursos de la JVM son coherentes. */
class MedicionSistemaTest {

    private final MedicionSistema sistema = new MedicionSistema();

    @Test
    @DisplayName("Monitorear memoria: la memoria usada está entre 0 y el máximo")
    void memoria() {
        assertTrue(sistema.memoriaMaximaMb() > 0);
        assertTrue(sistema.memoriaUsadaMb() <= sistema.memoriaMaximaMb());
        double porcentaje = sistema.memoriaPorcentaje();
        assertTrue(porcentaje >= 0 && porcentaje <= 100, "porcentaje: " + porcentaje);
    }

    @Test
    @DisplayName("CPU, disco, hilos y tiempo activo devuelven valores válidos")
    void recursos() {
        assertTrue(sistema.cpuProceso() >= 0 && sistema.cpuProceso() <= 100);
        assertTrue(sistema.discoLibrePorcentaje() >= 0 && sistema.discoLibrePorcentaje() <= 100);
        assertTrue(sistema.hilos() > 0);
        assertTrue(sistema.procesadores() > 0);
        assertTrue(sistema.tiempoActivoSegundos() >= 0);
    }
}
