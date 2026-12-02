package utp.citas.citas.service;

import utp.citas.citas.model.CitaDiaDTO;
import utp.citas.citas.security.UsuarioAutenticado;

import java.time.LocalDate;
import java.util.List;

/**
 * Citas del día y cambio de estado con reglas de transición validadas en el servidor.
 *
 * <pre>
 * PENDIENTE  → CONFIRMADA  ADMIN (o automático al completarse el pago)
 * PENDIENTE  → CANCELADA   PACIENTE (la suya) o ADMIN
 * CONFIRMADA → COMPLETADA  DOCTOR (solo su cita, hoy o anterior) o ADMIN
 * CONFIRMADA → CANCELADA   PACIENTE (la suya) o ADMIN
 * COMPLETADA, CANCELADA    estados finales
 * </pre>
 */
public interface CitaDiaService {

    /**
     * Lista las citas de un día ordenadas por hora.
     *
     * @param fecha    día a consultar; si es null se usa hoy en hora de Lima
     * @param idDoctor filtra por doctor (null = todos)
     * @param estado   filtra por estado (null = todos); lanza IllegalArgumentException si no existe
     */
    List<CitaDiaDTO> listarDelDia(LocalDate fecha, Integer idDoctor, String estado);

    /**
     * Cambia el estado de una cita aplicando las reglas de transición.
     *
     * @throws java.util.NoSuchElementException                          la cita no existe (404)
     * @throws IllegalArgumentException                                  estado desconocido (400)
     * @throws org.springframework.security.access.AccessDeniedException el actor no puede hacerlo (403)
     * @throws IllegalStateException                                     transición inválida (409)
     */
    CitaDiaDTO cambiarEstado(Integer idCita, String nuevoEstado, UsuarioAutenticado actor);
}
