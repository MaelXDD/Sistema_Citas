package utp.citas.citas.service;

/** Cambio de contraseña del doctor (obligatorio en el primer ingreso, cuando la contraseña es su DNI). */
public interface DoctorCredencialesService {

    /**
     * Valida las credenciales del doctor (correo + contraseña).
     *
     * @throws IllegalArgumentException credenciales incorrectas o doctor inactivo (400); el mensaje es
     *                                  el mismo en todos los casos para no revelar qué correos existen
     */
    utp.citas.citas.model.Doctor login(String correo, String password);

    /**
     * Cambia la contraseña del doctor y apaga {@code debe_cambiar_password}.
     *
     * @throws java.util.NoSuchElementException doctor inexistente (404)
     * @throws IllegalArgumentException         contraseña actual incorrecta, nueva débil o igual a la actual (400)
     */
    void cambiarPassword(Integer idDoctor, String actual, String nueva);
}
