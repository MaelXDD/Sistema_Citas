package utp.citas.citas.service;

import utp.citas.citas.model.Cita;

import java.util.List;

/**
 * Servicio encargado de la gestion de las citas medicas.
 * Define las operaciones de consulta y eliminacion sobre las citas
 * registradas en el sistema.
 */
public interface CitaService {

    /**
     * Crea una cita aplicando la regla de asegurados.
     *
     * <p>Si el paciente es asegurado la consulta es gratuita: monto 0 y estado
     * CONFIRMADA (no requiere pago). Si no lo es, el monto es la tarifa de la
     * especialidad del doctor y el estado inicial es PENDIENTE. Ni el monto ni
     * el estado se toman de lo que envíe el cliente.</p>
     *
     * @param cita cita con el paciente y el doctor (basta con sus identificadores)
     * @return la cita guardada
     */
    Cita crear(Cita cita);

    /**
     * Obtiene todas las citas registradas para un paciente especifico.
     *
     * @param idPaciente identificador del paciente
     * @return lista de citas asociadas al paciente
     */
    List<Cita> obtenerPorPaciente(Integer idPaciente);

    /**
     * Elimina una cita del sistema a partir de su identificador.
     *
     * @param idCita identificador de la cita a eliminar
     */
    void eliminarCita(Integer idCita);
}