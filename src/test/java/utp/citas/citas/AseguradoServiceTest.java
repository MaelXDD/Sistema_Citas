package utp.citas.citas;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import utp.citas.citas.model.Paciente;
import utp.citas.citas.repository.PacienteRepository;
import utp.citas.citas.service.impl.AseguradoServiceImpl;

/** Validación de asegurados por el admin y búsqueda por DNI o nombre. */
@ExtendWith(MockitoExtension.class)
class AseguradoServiceTest {

    @Mock
    private PacienteRepository pacienteRepository;

    @InjectMocks
    private AseguradoServiceImpl service;

    private Paciente paciente() {
        Paciente p = new Paciente();
        p.setIdPaciente(1);
        return p;
    }

    @Test
    void marcarAsegurado_guardaTipoYNumero_sinEspacios() {
        Paciente p = paciente();
        when(pacienteRepository.findById(1)).thenReturn(Optional.of(p));
        when(pacienteRepository.save(any(Paciente.class))).thenAnswer(inv -> inv.getArgument(0));

        Paciente r = service.actualizar(1, true, " SIS ", " 123-45 ");

        assertTrue(r.getAsegurado());
        assertEquals("SIS", r.getTipoSeguro());
        assertEquals("123-45", r.getNroSeguro());
    }

    @Test
    void asegurado_sinTipoNiNumero_esValido() {
        Paciente p = paciente();
        when(pacienteRepository.findById(1)).thenReturn(Optional.of(p));
        when(pacienteRepository.save(any(Paciente.class))).thenAnswer(inv -> inv.getArgument(0));

        Paciente r = service.actualizar(1, true, "  ", null);

        assertTrue(r.getAsegurado());
        assertNull(r.getTipoSeguro());
        assertNull(r.getNroSeguro());
    }

    @Test
    void quitarAsegurado_borraTipoYNumero() {
        Paciente p = paciente();
        p.setAsegurado(true);
        p.setTipoSeguro("ESSALUD");
        p.setNroSeguro("999");
        when(pacienteRepository.findById(1)).thenReturn(Optional.of(p));
        when(pacienteRepository.save(any(Paciente.class))).thenAnswer(inv -> inv.getArgument(0));

        Paciente r = service.actualizar(1, false, "ESSALUD", "999");

        assertFalse(r.getAsegurado());
        assertNull(r.getTipoSeguro());
        assertNull(r.getNroSeguro());
    }

    @Test
    void pacienteInexistente_lanzaNoSuchElement() {
        when(pacienteRepository.findById(9)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> service.actualizar(9, true, null, null));
    }

    @Test
    void tipoOnumeroDemasiadoLargo_lanzaIllegalArgument_ySinGuardar() {
        when(pacienteRepository.findById(1)).thenReturn(Optional.of(paciente()));

        assertThrows(IllegalArgumentException.class, () -> service.actualizar(1, true, "x".repeat(21), null));
        assertThrows(IllegalArgumentException.class, () -> service.actualizar(1, true, null, "9".repeat(31)));
        verify(pacienteRepository, never()).save(any(Paciente.class));
    }

    @Test
    void buscar_sinTexto_listaLosPrimeros() {
        when(pacienteRepository.listarPacientes(any(Pageable.class))).thenReturn(List.of());

        service.buscar("  ");

        verify(pacienteRepository).listarPacientes(any(Pageable.class));
        verify(pacienteRepository, never()).buscarPacientes(any(), any());
    }

    @Test
    void buscar_quitaComodinesDeLike() {
        when(pacienteRepository.buscarPacientes(eq("1234"), any(Pageable.class))).thenReturn(List.of());

        service.buscar(" 12%3_4 ");

        verify(pacienteRepository).buscarPacientes(eq("1234"), any(Pageable.class));
    }
}
