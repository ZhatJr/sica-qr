import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SICA-QR · Prueba de carga (monitoreo, «Simular carga»).
 *
 * Inicia sesión una vez y envía peticiones de solo lectura a la API (panel, secciones, consulta del día)
 * con varios usuarios a la vez. Al final muestra el rendimiento: transacciones por minuto, tiempo medio,
 * percentiles y errores. No modifica datos.
 *
 * Uso (Java 21, sin compilar):
 *   java scripts/PruebaCarga.java URL USUARIO CLAVE [PETICIONES] [USUARIOS_A_LA_VEZ]
 * Ejemplos:
 *   java scripts/PruebaCarga.java http://localhost:8080 admin admin123 300 10
 *   java scripts/PruebaCarga.java https://sica-qr.onrender.com direccion MiClave 200 5
 *
 * Mientras corre, el panel Monitoreo del sistema muestra la subida de transacciones por minuto.
 * Usar una cuenta de administrador o de dirección. Solo contra el sistema propio.
 */
public class PruebaCarga {

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Uso: java scripts/PruebaCarga.java URL USUARIO CLAVE [PETICIONES] [USUARIOS_A_LA_VEZ]");
            return;
        }
        String base = args[0].replaceAll("/+$", "");
        int total = args.length > 3 ? Integer.parseInt(args[3]) : 300;
        int concurrentes = args.length > 4 ? Integer.parseInt(args[4]) : 10;

        HttpClient cliente = HttpClient.newBuilder()
                .cookieHandler(new CookieManager())
                .connectTimeout(Duration.ofSeconds(90))   // en la nube gratuita el primer acceso despierta el servidor
                .build();

        // 1. Iniciar sesión (una sola vez: los intentos fallidos bloquean la cuenta)
        String cuerpo = "{\"usuario\":\"" + args[1] + "\",\"clave\":\"" + args[2].replace("\"", "\\\"") + "\"}";
        HttpResponse<String> login = cliente.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(120))
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
        if (login.statusCode() != 200) {
            System.out.println("No se pudo iniciar sesión (" + login.statusCode() + "): " + login.body());
            return;
        }

        String hoy = LocalDate.now().toString();
        String[] rutas = {
                "/api/panel/resumen?fecha=" + hoy,
                "/api/secciones",
                "/api/panel/tendencia?dias=30",
                "/api/asistencias?desde=" + hoy + "&hasta=" + hoy
        };

        System.out.printf("Prueba de carga contra %s: %d peticiones, %d usuarios a la vez%n", base, total, concurrentes);
        List<Long> tiempos = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger errores = new AtomicInteger();
        AtomicInteger hechas = new AtomicInteger();

        long inicio = System.nanoTime();
        try (ExecutorService hilos = Executors.newFixedThreadPool(concurrentes)) {
            List<Future<?>> tareas = new ArrayList<>();
            for (int i = 0; i < total; i++) {
                String ruta = rutas[i % rutas.length];
                tareas.add(hilos.submit(() -> {
                    long t0 = System.nanoTime();
                    try {
                        HttpResponse<Void> r = cliente.send(HttpRequest.newBuilder(URI.create(base + ruta))
                                .timeout(Duration.ofSeconds(30)).GET().build(), HttpResponse.BodyHandlers.discarding());
                        if (r.statusCode() >= 400) {
                            errores.incrementAndGet();
                        }
                    } catch (Exception e) {
                        errores.incrementAndGet();
                    }
                    tiempos.add((System.nanoTime() - t0) / 1_000_000);
                    int n = hechas.incrementAndGet();
                    if (n % 50 == 0) {
                        System.out.printf("  %d de %d...%n", n, total);
                    }
                }));
            }
            for (Future<?> t : tareas) {
                t.get();
            }
        }
        double segundos = (System.nanoTime() - inicio) / 1e9;

        // 2. Cerrar sesión
        cliente.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/logout"))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());

        // 3. Resultados
        List<Long> orden = new ArrayList<>(tiempos);
        Collections.sort(orden);
        double media = orden.stream().mapToLong(Long::longValue).average().orElse(0);
        double tasaErrores = errores.get() * 100.0 / total;
        long p95 = percentil(orden, 95);
        System.out.println();
        System.out.println("=============== RESULTADO ===============");
        System.out.printf("Peticiones            : %d (%d con error, %.1f %%)%n", total, errores.get(), tasaErrores);
        System.out.printf("Duración              : %.1f s%n", segundos);
        System.out.printf("Rendimiento           : %.1f peticiones/s = %.0f transacciones/min%n", total / segundos, total / segundos * 60);
        System.out.printf("Tiempo medio          : %.0f ms%n", media);
        System.out.printf("Percentil 50 / 95 / 99: %d / %d / %d ms%n", percentil(orden, 50), p95, percentil(orden, 99));
        System.out.printf("Máximo                : %d ms%n", orden.isEmpty() ? 0 : orden.get(orden.size() - 1));
        boolean correcto = p95 <= 3000 && tasaErrores <= 1;
        System.out.println("Meta (p95 ≤ 3000 ms y errores ≤ 1 %): " + (correcto ? "CORRECTO" : "NO CUMPLE"));
    }

    private static long percentil(List<Long> ordenados, int p) {
        if (ordenados.isEmpty()) {
            return 0;
        }
        int i = (int) Math.ceil(p / 100.0 * ordenados.size()) - 1;
        return ordenados.get(Math.max(0, Math.min(i, ordenados.size() - 1)));
    }
}
