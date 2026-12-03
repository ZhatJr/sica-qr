package pe.edu.utp.sicaqr.monitoreo;

import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Cuenta las sesiones abiertas (usuarios conectados). Solo se crea una sesión al iniciar sesión;
 * se cierra al salir o a los 30 minutos sin uso.
 */
@Component
public class ContadorSesiones implements HttpSessionListener {

    private final AtomicInteger activas = new AtomicInteger();
    private final AtomicInteger maximo = new AtomicInteger();

    @Override
    public void sessionCreated(HttpSessionEvent evento) {
        int ahora = activas.incrementAndGet();
        maximo.accumulateAndGet(ahora, Math::max);
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent evento) {
        activas.updateAndGet(n -> Math.max(0, n - 1));
    }

    public int activas() {
        return activas.get();
    }

    /** Mayor cantidad de usuarios conectados a la vez desde el arranque. */
    public int maximo() {
        return maximo.get();
    }
}
