package utp.citas.citas.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Fila de la lista de citas del día (vistas Admin y Doctor).
 * Es un DTO plano: evita relaciones perezosas y datos de más (p. ej. contraseñas).
 *
 * @param gratuita true si el paciente es asegurado y el monto es 0
 * @param idPago   null si la cita no tiene pago (asegurados)
 */
public record CitaDiaDTO(
        Integer idCita,
        LocalDate fecha,
        LocalTime hora,
        Integer idPaciente,
        String paciente,
        String dni,
        Integer edad,
        Boolean asegurado,
        Integer idDoctor,
        String doctor,
        String especialidad,
        String motivo,
        String estado,
        BigDecimal monto,
        Boolean gratuita,
        Integer idPago,
        String estadoPago
) {
}
