package utp.citas.citas.service.impl;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utp.citas.citas.model.Cita;
import utp.citas.citas.model.CitaDiaDTO;
import utp.citas.citas.model.Doctor;
import utp.citas.citas.model.Paciente;
import utp.citas.citas.model.Pago;
import utp.citas.citas.repository.CitaRepository;
import utp.citas.citas.repository.PagoRepository;
import utp.citas.citas.security.UsuarioAutenticado;
import utp.citas.citas.service.CitaDiaService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CitaDiaServiceImpl implements CitaDiaService {

    static final String PENDIENTE  = "PENDIENTE";
    static final String CONFIRMADA = "CONFIRMADA";
    static final String COMPLETADA = "COMPLETADA";
    static final String CANCELADA  = "CANCELADA";

    private static final String ROL_ADMIN  = "ADMIN";
    private static final String ROL_DOCTOR = "DOCTOR";

    private static final Set<String> ESTADOS = Set.of(PENDIENTE, CONFIRMADA, COMPLETADA, CANCELADA);

    /** Transiciones válidas; COMPLETADA y CANCELADA son estados finales (sin salida). */
    private static final Map<String, Set<String>> TRANSICIONES = Map.of(
            PENDIENTE,  Set.of(CONFIRMADA, CANCELADA),
            CONFIRMADA, Set.of(COMPLETADA, CANCELADA),
            COMPLETADA, Set.of(),
            CANCELADA,  Set.of()
    );

    private final CitaRepository citaRepository;
    private final PagoRepository pagoRepository;
    private final Clock clock;

    public CitaDiaServiceImpl(CitaRepository citaRepository, PagoRepository pagoRepository, Clock clock) {
        this.citaRepository = citaRepository;
        this.pagoRepository = pagoRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CitaDiaDTO> listarDelDia(LocalDate fecha, Integer idDoctor, String estado) {
        LocalDate dia = fecha != null ? fecha : hoy();
        String estadoFiltro = (estado == null || estado.isBlank()) ? null : normalizarEstado(estado);

        List<Cita> citas = idDoctor != null
                ? citaRepository.findDelDiaPorDoctor(dia, idDoctor)
                : citaRepository.findDelDia(dia);

        if (estadoFiltro != null) {
            citas = citas.stream().filter(c -> estadoFiltro.equals(c.getEstado())).toList();
        }
        if (citas.isEmpty()) {
            return List.of();
        }

        // Un solo query para los pagos de todas las citas (evita N+1).
        List<Integer> ids = citas.stream().map(Cita::getIdCita).toList();
        Map<Integer, Pago> pagos = pagoRepository.findByCitaIds(ids).stream()
                .collect(Collectors.toMap(p -> p.getCita().getIdCita(), Function.identity(), (a, b) -> a));

        return citas.stream().map(c -> aDto(c, pagos.get(c.getIdCita()))).toList();
    }

    @Override
    @Transactional
    public CitaDiaDTO cambiarEstado(Integer idCita, String nuevoEstado, UsuarioAutenticado actor) {
        String nuevo = normalizarEstado(nuevoEstado);
        Cita cita = citaRepository.findDetalleById(idCita)
                .orElseThrow(() -> new NoSuchElementException("Cita no encontrada con id: " + idCita));

        // 1) ¿Quién puede? (primero, para no revelar el estado de citas ajenas)
        validarActor(cita, nuevo, actor);

        // 2) ¿Es una transición válida desde el estado actual?
        String actual = cita.getEstado();
        if (!TRANSICIONES.getOrDefault(actual, Set.of()).contains(nuevo)) {
            throw new IllegalStateException(
                    "No se puede pasar una cita de " + actual + " a " + nuevo + ".");
        }

        // 3) El doctor puede cerrar una cita olvidada (fecha anterior), pero no una futura.
        if (ROL_DOCTOR.equals(actor.rol()) && cita.getFechaCita().isAfter(hoy())) {
            throw new IllegalStateException("No se puede completar una cita futura.");
        }

        cita.setEstado(nuevo);
        if (COMPLETADA.equals(nuevo)) {
            cita.setFechaAtencion(LocalDateTime.now(clock));
        }
        if (CANCELADA.equals(nuevo)) {
            // Igual que DELETE /api/citas/{id}: al cancelar se elimina el pago asociado.
            pagoRepository.deleteByCita_IdCita(idCita);
        }
        Cita guardada = citaRepository.save(cita);

        Pago pago = CANCELADA.equals(nuevo) ? null : pagoRepository.findByCita_IdCita(idCita).orElse(null);
        return aDto(guardada, pago);
    }

    // ─── Reglas ──────────────────────────────────────────────────────────────

    private void validarActor(Cita cita, String nuevo, UsuarioAutenticado actor) {
        if (actor == null) {
            throw new AccessDeniedException("Acceso denegado.");
        }
        if (ROL_ADMIN.equals(actor.rol())) {
            return;
        }
        if (ROL_DOCTOR.equals(actor.rol())) {
            if (!COMPLETADA.equals(nuevo)) {
                throw new AccessDeniedException("El doctor solo puede marcar citas como completadas.");
            }
            // Nunca se confía en un id enviado por el cliente: se compara con el id del token.
            if (!cita.getDoctor().getIdDoctor().equals(actor.id())) {
                throw new AccessDeniedException("La cita no pertenece a este doctor.");
            }
            return;
        }
        throw new AccessDeniedException("Acceso denegado.");
    }

    private String normalizarEstado(String estado) {
        String e = estado == null ? "" : estado.trim().toUpperCase();
        if (!ESTADOS.contains(e)) {
            throw new IllegalArgumentException(
                    "Estado no válido. Valores permitidos: PENDIENTE, CONFIRMADA, COMPLETADA, CANCELADA.");
        }
        return e;
    }

    /** "Hoy" en hora de Lima (el reloj trae la zona), no la del servidor. */
    private LocalDate hoy() {
        return LocalDate.now(clock);
    }

    private CitaDiaDTO aDto(Cita c, Pago pago) {
        Paciente p = c.getPaciente();
        Doctor d = c.getDoctor();
        boolean asegurado = Boolean.TRUE.equals(p.getAsegurado());
        BigDecimal monto = c.getMonto() != null ? c.getMonto() : BigDecimal.ZERO;
        Integer edad = p.getFechaNac() != null ? Period.between(p.getFechaNac(), hoy()).getYears() : null;

        return new CitaDiaDTO(
                c.getIdCita(),
                c.getFechaCita(),
                c.getHoraCita(),
                p.getIdPaciente(),
                p.getNombres() + " " + p.getApellidos(),
                p.getDni(),
                edad,
                asegurado,
                d.getIdDoctor(),
                d.getNombres() + " " + d.getApellidos(),
                d.getEspecialidad().getNombre(),
                c.getMotivo(),
                c.getEstado(),
                monto,
                asegurado && monto.signum() == 0,
                pago != null ? pago.getIdPago() : null,
                pago != null ? pago.getEstadoPago() : null
        );
    }
}
