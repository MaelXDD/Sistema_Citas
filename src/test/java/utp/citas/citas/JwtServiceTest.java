package utp.citas.citas;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import utp.citas.citas.security.JwtService;
import utp.citas.citas.security.UsuarioAutenticado;

/** JWT por rol: el id del token es el de la tabla del rol; el secreto es obligatorio. */
class JwtServiceTest {

    private static final String SECRETO = "0123456789abcdef0123456789abcdef";

    @Test
    void tokenDeDoctor_conservaIdRolYNombre() {
        JwtService jwt = new JwtService(SECRETO, "citas-api", 8);

        String token = jwt.emitir(5, "DOCTOR", "Carlos");
        UsuarioAutenticado u = jwt.validar(token).orElseThrow();

        assertEquals(5, u.id());
        assertEquals("DOCTOR", u.rol());
        assertEquals("Carlos", u.nombre());
    }

    @Test
    void tokenFirmadoConOtroSecreto_noValida() {
        String token = new JwtService(SECRETO, "citas-api", 8).emitir(5, "DOCTOR", "Carlos");
        JwtService otro = new JwtService("fedcba9876543210fedcba9876543210", "citas-api", 8);

        assertTrue(otro.validar(token).isEmpty());
    }

    @Test
    void sinSecreto_laAplicacionNoArranca() {
        assertThrows(IllegalStateException.class, () -> new JwtService("", "citas-api", 8));
        assertThrows(IllegalStateException.class, () -> new JwtService("corto", "citas-api", 8));
    }
}
