package pe.edu.utp.sicaqr.servicio;

import com.google.common.base.Preconditions;
import com.google.common.hash.Hashing;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/**
 * Cifrado de contraseñas con BCrypt (RNF-04).
 * BCrypt genera una sal distinta para cada contraseña y es lento a propósito, por lo que
 * adivinar una contraseña a partir de su hash cuesta mucho tiempo.
 * <p>
 * Las cuentas creadas antes de este cambio tienen el hash anterior (SHA-256 con una sal
 * fija). Se siguen aceptando y, al iniciar sesión, se reemplazan por BCrypt.
 */
public final class UtilClave {

    /** Costo de BCrypt: 2^10 rondas (unos milisegundos por verificación). */
    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder(10);

    /** BCrypt solo considera los primeros 72 bytes de la contraseña. */
    public static final int MAXIMO_BYTES = 72;

    private static final String SAL_ANTERIOR = "SICA-QR-14762";
    private static final Pattern HASH_ANTERIOR = Pattern.compile("[0-9a-f]{64}");

    private UtilClave() {
    }

    /**
     * Calcula el hash de una contraseña.
     *
     * @param clave contraseña en texto plano
     * @return hash BCrypt de 60 caracteres, por ejemplo {@code $2a$10$...}
     */
    public static String cifrar(String clave) {
        Preconditions.checkNotNull(clave, "La clave no puede ser nula");
        Preconditions.checkArgument(clave.getBytes(StandardCharsets.UTF_8).length <= MAXIMO_BYTES,
                "La clave es demasiado larga");
        return BCRYPT.encode(clave);
    }

    /** Indica si una contraseña corresponde al hash almacenado (BCrypt o el formato anterior). */
    public static boolean coincide(String claveEscrita, String hashGuardado) {
        if (claveEscrita == null || hashGuardado == null) {
            return false;
        }
        if (esFormatoAnterior(hashGuardado)) {
            // Comparación en tiempo constante, para no dar pistas por la demora
            return MessageDigest.isEqual(
                    hashAnterior(claveEscrita).getBytes(StandardCharsets.US_ASCII),
                    hashGuardado.getBytes(StandardCharsets.US_ASCII));
        }
        try {
            return BCRYPT.matches(claveEscrita, hashGuardado);
        } catch (IllegalArgumentException e) {
            return false;   // contraseña de más de 72 bytes u hash con otro formato
        }
    }

    /** El hash es del formato anterior (SHA-256) y conviene reemplazarlo por BCrypt. */
    public static boolean esFormatoAnterior(String hashGuardado) {
        return hashGuardado != null && HASH_ANTERIOR.matcher(hashGuardado).matches();
    }

    /** Hash del formato anterior: SHA-256 de la sal fija más la contraseña. */
    static String hashAnterior(String clave) {
        return Hashing.sha256()
                .hashString(SAL_ANTERIOR + clave, StandardCharsets.UTF_8)
                .toString();
    }
}
