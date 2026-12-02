package utp.citas.citas;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import utp.citas.citas.model.Cita;
import utp.citas.citas.model.CitaDiaDTO;
import utp.citas.citas.model.Doctor;
import utp.citas.citas.model.Especialidad;
import utp.citas.citas.model.Paciente;
import utp.citas.citas.model.Pago;
import utp.citas.citas.repository.CitaRepository;
import utp.citas.citas.repository.PagoRepository;
import utp.citas.citas.security.UsuarioAutenticado;
import utp.citas.citas.service.impl.CitaDiaServiceImpl;

/**
 * Citas del día: "hoy" en hora de Lima, filtros y reglas de transición de estado.
 * El reloj está fijo en 2026-12-02T03:00Z = 2026-12-01 22:00 en Lima (en UTC ya sería 2 de diciembre).
 */
@ExtendWith(MockitoExtension.class)
class CitaDiaServiceTest {

    private static final LocalDate HOY_LIMA = LocalDate.of(2026, 12, 1);

    @Mock
    private CitaRepository citaRepository;

    @Mock
    private PagoRepository pagoRepository;

    private CitaDiaServiceImpl service;

    private final UsuarioAutenticado admin = new UsuarioAutenticado(1, "ADMIN", "Admin");
    private final UsuarioAutenticado doctor5 = new UsuarioAutenticado(5, "DOCTOR", "Dra. Ruiz");
    private final UsuarioAutenticado paciente = new UsuarioAutenticado(9, "PACIENTE", "Ana");

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(Instant.parse("2026-12-02T03:00:00Z"), ZoneId.of("America/Lima"));
        service = new CitaDiaServiceImpl(citaRepository, pagoRepository, reloj);
    }

    private Cita cita(int id, int idDoctor, String estado, LocalDate fecha) {
        Especialidad esp = new Especialidad();
        esp.setNombre("Cardiología");

        Doctor d = new Doctor();
        d.setIdDoctor(idDoctor);
        d.setNombres("Lucía");
        d.setApellidos("Ruiz");
        d.setEspecialidad(esp);

        Paciente p = new Paciente();
        p.setIdPaciente(9);
        p.setNombres("Ana");
        p.setApellidos("Pérez");
        p.setDni("12345678");
        p.setFechaNac(LocalDate.of(1990, 12, 2)); // cumple 36 mañana: hoy tiene 35

        Cita c = new Cita();
        c.setIdCita(id);
        c.setPaciente(p);
        c.setDoctor(d);
        c.setFechaCita(fecha);
        c.setHoraCita(LocalTime.of(9, 30));
        c.setEstado(estado);
        c.setMonto(new BigDecimal("50.00"));
        return c;
    }

    private void stubGuardado(Cita c) {
        when(citaRepository.findDetalleById(c.getIdCita())).thenReturn(Optional.of(c));
        when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pagoRepository.findByCita_IdCita(c.getIdCita())).thenReturn(Optional.empty());
    }

    // ─── Listado ─────────────────────────────────────────────────────────────

    @Test
    void listar_sinFecha_usaHoyEnHoraDeLima() {
        when(citaRepository.findDelDia(HOY_LIMA)).thenReturn(List.of());

        assertTrue(service.listarDelDia(null, null, null).isEmpty());
        verify(citaRepository).findDelDia(HOY_LIMA);
        verify(citaRepository, never()).findDelDia(LocalDate.of(2026, 12, 2));
    }

    @Test
    void listar_armaDto_conPagoEdadYGratuita() {
        Cita c = cita(10, 5, "CONFIRMADA", HOY_LIMA);
        c.getPaciente().setAsegurado(true);
        c.setMonto(BigDecimal.ZERO);
        when(citaRepository.findDelDia(HOY_LIMA)).thenReturn(List.of(c));
        when(pagoRepository.findByCitaIds(List.of(10))).thenReturn(List.of());

        CitaDiaDTO dto = service.listarDelDia(HOY_LIMA, null, null).get(0);

        assertEquals("Ana Pérez", dto.paciente());
        assertEquals("Lucía Ruiz", dto.doctor());
        assertEquals("Cardiología", dto.especialidad());
        assertEquals(35, dto.edad());
        assertTrue(dto.gratuita());
        assertNull(dto.idPago());
        assertNull(dto.estadoPago());
    }

    @Test
    void listar_noAsegurado_traeEstadoDelPago() {
        Cita c = cita(10, 5, "CONFIRMADA", HOY_LIMA);
        Pago pago = new Pago();
        pago.setIdPago(77);
        pago.setCita(c);
        pago.setEstadoPago("COMPLETADO");
        when(citaRepository.findDelDia(HOY_LIMA)).thenReturn(List.of(c));
        when(pagoRepository.findByCitaIds(List.of(10))).thenReturn(List.of(pago));

        CitaDiaDTO dto = service.listarDelDia(HOY_LIMA, null, null).get(0);

        assertFalse(dto.gratuita());
        assertEquals(77, dto.idPago());
        assertEquals("COMPLETADO", dto.estadoPago());
    }

    @Test
    void listar_porDoctor_usaLaConsultaDelDoctor() {
        when(citaRepository.findDelDiaPorDoctor(HOY_LIMA, 5)).thenReturn(List.of());

        service.listarDelDia(HOY_LIMA, 5, null);

        verify(citaRepository).findDelDiaPorDoctor(HOY_LIMA, 5);
        verify(citaRepository, never()).findDelDia(any());
    }

    @Test
    void listar_filtraPorEstado_sinImportarMayusculas() {
        Cita confirmada = cita(1, 5, "CONFIRMADA", HOY_LIMA);
        Cita pendiente = cita(2, 5, "PENDIENTE", HOY_LIMA);
        when(citaRepository.findDelDia(HOY_LIMA)).thenReturn(List.of(confirmada, pendiente));
        when(pagoRepository.findByCitaIds(List.of(1))).thenReturn(List.of());

        List<CitaDiaDTO> r = service.listarDelDia(HOY_LIMA, null, "confirmada");

        assertEquals(1, r.size());
        assertEquals("CONFIRMADA", r.get(0).estado());
    }

    @Test
    void listar_estadoDesconocido_lanzaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> service.listarDelDia(HOY_LIMA, null, "ATENDIDA"));
    }

    // ─── Transiciones ────────────────────────────────────────────────────────

    @Test
    void admin_pendienteAConfirmada() {
        Cita c = cita(1, 5, "PENDIENTE", HOY_LIMA);
        stubGuardado(c);

        CitaDiaDTO dto = service.cambiarEstado(1, "CONFIRMADA", admin);

        assertEquals("CONFIRMADA", dto.estado());
    }

    @Test
    void admin_completar_guardaFechaAtencionEnHoraDeLima() {
        Cita c = cita(1, 5, "CONFIRMADA", HOY_LIMA);
        stubGuardado(c);

        service.cambiarEstado(1, "COMPLETADA", admin);

        assertEquals(LocalDateTime.of(2026, 12, 1, 22, 0), c.getFechaAtencion());
    }

    @Test
    void cancelar_eliminaElPagoAsociado() {
        Cita c = cita(1, 5, "CONFIRMADA", HOY_LIMA);
        when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));
        when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        CitaDiaDTO dto = service.cambiarEstado(1, "CANCELADA", admin);

        assertEquals("CANCELADA", dto.estado());
        verify(pagoRepository).deleteByCita_IdCita(1);
    }

    @Test
    void estadosFinales_noTienenSalida() {
        for (String final_ : List.of("COMPLETADA", "CANCELADA")) {
            for (String destino : List.of("PENDIENTE", "CONFIRMADA", "COMPLETADA", "CANCELADA")) {
                Cita c = cita(1, 5, final_, HOY_LIMA);
                when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));

                assertThrows(IllegalStateException.class, () -> service.cambiarEstado(1, destino, admin),
                        final_ + " → " + destino);
                assertEquals(final_, c.getEstado());
            }
        }
        verify(citaRepository, never()).save(any(Cita.class));
    }

    @Test
    void pendiente_noPuedeCompletarse() {
        Cita c = cita(1, 5, "PENDIENTE", HOY_LIMA);
        when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));

        assertThrows(IllegalStateException.class, () -> service.cambiarEstado(1, "COMPLETADA", admin));
        verify(citaRepository, never()).save(any(Cita.class));
    }

    @Test
    void confirmada_noVuelveAPendiente() {
        Cita c = cita(1, 5, "CONFIRMADA", HOY_LIMA);
        when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));

        assertThrows(IllegalStateException.class, () -> service.cambiarEstado(1, "PENDIENTE", admin));
    }

    @Test
    void estadoDesconocido_lanzaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(1, "ATENDIDA", admin));
        verifyNoInteractions(citaRepository);
    }

    @Test
    void citaInexistente_lanzaNoSuchElement() {
        when(citaRepository.findDetalleById(99)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> service.cambiarEstado(99, "CONFIRMADA", admin));
    }

    // ─── Reglas del doctor y autorización ────────────────────────────────────

    @Test
    void doctor_completaSuCitaDeHoy() {
        Cita c = cita(1, 5, "CONFIRMADA", HOY_LIMA);
        stubGuardado(c);

        CitaDiaDTO dto = service.cambiarEstado(1, "COMPLETADA", doctor5);

        assertEquals("COMPLETADA", dto.estado());
        assertNotNull(c.getFechaAtencion());
    }

    @Test
    void doctor_puedeCerrarUnaCitaOlvidadaDeAyer() {
        Cita c = cita(1, 5, "CONFIRMADA", HOY_LIMA.minusDays(1));
        stubGuardado(c);

        assertEquals("COMPLETADA", service.cambiarEstado(1, "COMPLETADA", doctor5).estado());
    }

    @Test
    void doctor_noPuedeCompletarUnaCitaFutura() {
        // Para el servidor (UTC) mañana de Lima ya sería "hoy": aquí debe seguir siendo futura.
        Cita c = cita(1, 5, "CONFIRMADA", LocalDate.of(2026, 12, 2));
        when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));

        assertThrows(IllegalStateException.class, () -> service.cambiarEstado(1, "COMPLETADA", doctor5));
        assertEquals("CONFIRMADA", c.getEstado());
        verify(citaRepository, never()).save(any(Cita.class));
    }

    @Test
    void doctor_noPuedeCompletarCitaDeOtroDoctor() {
        Cita c = cita(1, 6, "CONFIRMADA", HOY_LIMA);
        when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));

        assertThrows(AccessDeniedException.class, () -> service.cambiarEstado(1, "COMPLETADA", doctor5));
        verify(citaRepository, never()).save(any(Cita.class));
    }

    @Test
    void doctor_soloPuedeCompletar_noCancelarNiConfirmar() {
        Cita c = cita(1, 5, "PENDIENTE", HOY_LIMA);
        when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));

        assertThrows(AccessDeniedException.class, () -> service.cambiarEstado(1, "CANCELADA", doctor5));
        assertThrows(AccessDeniedException.class, () -> service.cambiarEstado(1, "CONFIRMADA", doctor5));
    }

    @Test
    void paciente_noPuedeCambiarEstadosPorEstaApi() {
        Cita c = cita(1, 5, "CONFIRMADA", HOY_LIMA);
        when(citaRepository.findDetalleById(1)).thenReturn(Optional.of(c));

        assertThrows(AccessDeniedException.class, () -> service.cambiarEstado(1, "CANCELADA", paciente));
        verify(citaRepository, never()).save(any(Cita.class));
    }
}
