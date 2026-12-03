package pe.edu.utp.sicaqr.servicio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import pe.edu.utp.sicaqr.seguridad.ReglaNegocioException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas de la política de contraseñas: la clave temporal que genera el administrador
 * y la validación de la clave nueva que elige el usuario.
 */
class PoliticaClaveTest {

    @RepeatedTest(20)
    @DisplayName("La clave temporal tiene 5 letras y 3 números y cumple la política")
    void claveTemporalCumpleLaPolitica() {
        String clave = ServicioUsuariosImpl.generarClave();
        assertTrue(clave.matches("[a-zA-Z]{5}\\d{3}"), clave);
        assertDoesNotThrow(() -> ServicioAutenticacionImpl.validarClaveNueva(clave));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc12", "abcdefgh", "12345678", "        ",
            "clave1234567890clave1234567890clave1234567890clave1234567890clave1"})
    @DisplayName("Se rechazan claves cortas, solo letras, solo números o de más de 64 caracteres")
    void clavesDebiles(String clave) {
        assertThrows(ReglaNegocioException.class, () -> ServicioAutenticacionImpl.validarClaveNueva(clave));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("Se rechaza la clave vacía")
    void claveVacia(String clave) {
        assertThrows(ReglaNegocioException.class, () -> ServicioAutenticacionImpl.validarClaveNueva(clave));
    }

    @ParameterizedTest
    @ValueSource(strings = {"colegio2026", "Piura1476", "a1b2c3d4"})
    @DisplayName("Se aceptan claves de 8 o más caracteres con letras y números")
    void clavesValidas(String clave) {
        assertDoesNotThrow(() -> ServicioAutenticacionImpl.validarClaveNueva(clave));
    }
}
