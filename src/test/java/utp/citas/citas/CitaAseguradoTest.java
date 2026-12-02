package utp.citas.citas;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import utp.citas.citas.model.Cita;
import utp.citas.citas.model.Doctor;
import utp.citas.citas.model.Especialidad;
import utp.citas.citas.model.Paciente;
import utp.citas.citas.repository.CitaRepository;
import utp.citas.citas.repository.DoctorRepository;
import utp.citas.citas.repository.PacienteRepository;
import utp.citas.citas.service.impl.CitaServicelmpl;

/**
 * Regla de asegurados: la consulta del asegurado es gratuita (monto 0, CONFIRMADA, sin pago);
 * la del no asegurado cuesta la tarifa de la especialidad y nace PENDIENTE.
 */
@ExtendWith(MockitoExtension.class)
public class CitaAseguradoTest {

    @Mock
    private CitaRepository citaRepository;

    @Mock
    private PacienteRepository pacienteRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @InjectMocks
    private CitaServicelmpl citaService;

    private Cita citaConIds() {
        Paciente p = new Paciente();
        p.setIdPaciente(1);
        Doctor d = new Doctor();
        d.setIdDoctor(2);
        Cita cita = new Cita();
        cita.setPaciente(p);
        cita.setDoctor(d);
        // Valores que el cliente intenta imponer: el servidor debe ignorarlos.
        cita.setEstado("COMPLETADA");
        cita.setMonto(new BigDecimal("1.00"));
        return cita;
    }

    private Doctor doctorConTarifa(BigDecimal tarifa) {
        Especialidad e = new Especialidad();
        e.setMonto(tarifa);
        Doctor d = new Doctor();
        d.setIdDoctor(2);
        d.setEspecialidad(e);
        return d;
    }

    @Test
    void pacienteAsegurado_citaGratuitaYConfirmada() {
        Paciente asegurado = new Paciente();
        asegurado.setIdPaciente(1);
        asegurado.setAsegurado(true);

        when(pacienteRepository.findById(1)).thenReturn(Optional.of(asegurado));
        when(doctorRepository.findById(2)).thenReturn(Optional.of(doctorConTarifa(new BigDecimal("50.00"))));
        when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        Cita resultado = citaService.crear(citaConIds());

        assertEquals(0, BigDecimal.ZERO.compareTo(resultado.getMonto()));
        assertEquals("CONFIRMADA", resultado.getEstado());
    }

    @Test
    void pacienteNoAsegurado_pagaTarifaYQuedaPendiente() {
        Paciente normal = new Paciente();
        normal.setIdPaciente(1);
        normal.setAsegurado(false);

        when(pacienteRepository.findById(1)).thenReturn(Optional.of(normal));
        when(doctorRepository.findById(2)).thenReturn(Optional.of(doctorConTarifa(new BigDecimal("50.00"))));
        when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        Cita resultado = citaService.crear(citaConIds());

        assertEquals(0, new BigDecimal("50.00").compareTo(resultado.getMonto()));
        assertEquals("PENDIENTE", resultado.getEstado());
    }

    @Test
    void noAsegurado_conEspecialidadSinTarifa_lanzaIllegalArgument() {
        Paciente normal = new Paciente();
        normal.setIdPaciente(1);

        when(pacienteRepository.findById(1)).thenReturn(Optional.of(normal));
        when(doctorRepository.findById(2)).thenReturn(Optional.of(doctorConTarifa(null)));

        assertThrows(IllegalArgumentException.class, () -> citaService.crear(citaConIds()));
        verify(citaRepository, never()).save(any(Cita.class));
    }

    @Test
    void pacienteInexistente_lanzaNoSuchElement() {
        when(pacienteRepository.findById(1)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> citaService.crear(citaConIds()));
        verify(citaRepository, never()).save(any(Cita.class));
    }
}
