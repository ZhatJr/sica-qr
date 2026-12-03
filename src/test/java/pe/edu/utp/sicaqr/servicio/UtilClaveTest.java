package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias de {@link UtilClave}: contraseñas cifradas con BCrypt (RNF-04). */
class UtilClaveTest {

    @Test
    @DisplayName("La contraseña no se guarda en texto plano: se guarda su hash BCrypt")
    void elHashNoEsLaClave() {
        String hash = UtilClave.cifrar("admin123");
        assertNotEquals("admin123", hash);
        assertTrue(hash.startsWith("$2"), "Los hash BCrypt empiezan con $2a$, $2b$ o $2y$");
        assertEquals(60, hash.length(), "BCrypt produce 60 caracteres");
        assertFalse(UtilClave.esFormatoAnterior(hash));
    }

    @Test
    @DisplayName("Cada contraseña tiene su propia sal: la misma clave da hash distintos")
    void salDistinta() {
        String primero = UtilClave.cifrar("auxiliar123");
        String segundo = UtilClave.cifrar("auxiliar123");
        assertNotEquals(primero, segundo);
        assertTrue(UtilClave.coincide("auxiliar123", primero));
        assertTrue(UtilClave.coincide("auxiliar123", segundo));
    }

    @Test
    @DisplayName("Acepta la clave correcta y rechaza una incorrecta")
    void verificaEnAmbosSentidos() {
        String hash = UtilClave.cifrar("auxiliar123");
        assertTrue(UtilClave.coincide("auxiliar123", hash));
        assertFalse(UtilClave.coincide("auxiliar124", hash));
        assertFalse(UtilClave.coincide(null, hash));
        assertFalse(UtilClave.coincide("auxiliar123", null));
    }

    @Test
    @DisplayName("Acepta el hash que genera PostgreSQL (pgcrypto) en el script de datos de prueba")
    void coincideConLaBaseDeDatos() {
        // crypt('admin123', gen_salt('bf', 10)), como en 02_SICA_QR_datos_prueba.sql
        String hashDeLaBase = "$2a$10$8vtSqH8xT4w7hzPIIHrshexn681V2gK6ukdtm0nlHq.nVFtAoZaGm";
        assertTrue(UtilClave.coincide("admin123", hashDeLaBase));
        assertFalse(UtilClave.coincide("admin124", hashDeLaBase));
    }

    @Test
    @DisplayName("Las cuentas con el hash anterior (SHA-256) siguen entrando hasta que se migran")
    void hashAnterior() {
        // Hash que tenía 'admin' antes del cambio a BCrypt
        String anterior = "374ca1c6dcf652ef60b85fd5266c6a578c471362b27e8f2b978f73c786c1587d";
        assertTrue(UtilClave.esFormatoAnterior(anterior));
        assertTrue(UtilClave.coincide("admin123", anterior));
        assertFalse(UtilClave.coincide("admin124", anterior));
    }

    @Test
    @DisplayName("No se cifra una contraseña de más de 72 bytes, el límite de BCrypt")
    void claveDemasiadoLarga() {
        assertThrows(IllegalArgumentException.class, () -> UtilClave.cifrar("a1".repeat(37)));
    }
}
