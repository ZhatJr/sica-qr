package pe.edu.utp.sicaqr.monitoreo;

import org.springframework.stereotype.Component;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.OperatingSystemMXBean;

/**
 * Lectura de los recursos de la máquina y de la JVM: CPU, memoria, disco, hilos y tiempo activo.
 * Usa las interfaces de gestión de Java (JMX), las mismas que muestran JConsole o VisualVM.
 */
@Component
public class MedicionSistema {

    /** Uso de CPU del proceso de SICA-QR, de 0 a 100. */
    public double cpuProceso() {
        OperatingSystemMXBean so = ManagementFactory.getOperatingSystemMXBean();
        if (so instanceof com.sun.management.OperatingSystemMXBean sun) {
            double carga = sun.getProcessCpuLoad();
            return carga < 0 ? 0 : redondear(carga * 100);
        }
        return 0;
    }

    /** Uso de CPU de toda la máquina (o del contenedor en la nube), de 0 a 100. */
    public double cpuSistema() {
        OperatingSystemMXBean so = ManagementFactory.getOperatingSystemMXBean();
        if (so instanceof com.sun.management.OperatingSystemMXBean sun) {
            double carga = sun.getCpuLoad();
            return carga < 0 ? 0 : redondear(carga * 100);
        }
        return 0;
    }

    /** Memoria de trabajo de Java (heap) en uso, en MB. */
    public long memoriaUsadaMb() {
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / (1024 * 1024);
    }

    /** Memoria de trabajo máxima que puede usar Java, en MB. */
    public long memoriaMaximaMb() {
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long maximo = heap.getMax() > 0 ? heap.getMax() : heap.getCommitted();
        return maximo / (1024 * 1024);
    }

    /** Porcentaje de la memoria de trabajo en uso, de 0 a 100. */
    public double memoriaPorcentaje() {
        long maximo = memoriaMaximaMb();
        return maximo == 0 ? 0 : redondear(memoriaUsadaMb() * 100.0 / maximo);
    }

    /** Porcentaje del disco libre donde corre el sistema (fotos, documentos y logs). */
    public double discoLibrePorcentaje() {
        File carpeta = new File(".").getAbsoluteFile();
        long total = carpeta.getTotalSpace();
        return total == 0 ? 100 : redondear(carpeta.getUsableSpace() * 100.0 / total);
    }

    public int hilos() {
        return ManagementFactory.getThreadMXBean().getThreadCount();
    }

    public int procesadores() {
        return Runtime.getRuntime().availableProcessors();
    }

    /** Tiempo desde que arrancó el sistema, en segundos. */
    public long tiempoActivoSegundos() {
        return ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
    }

    static double redondear(double valor) {
        return Math.round(valor * 10) / 10.0;
    }
}
