package utp.citas.citas.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utp.citas.citas.model.Cita;
import utp.citas.citas.model.Doctor;
import utp.citas.citas.model.Paciente;
import utp.citas.citas.repository.CitaRepository;
import utp.citas.citas.repository.DoctorRepository;
import utp.citas.citas.repository.PacienteRepository;
import utp.citas.citas.service.CitaService;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class CitaServicelmpl implements CitaService {

    private static final String ESTADO_PENDIENTE  = "PENDIENTE";
    private static final String ESTADO_CONFIRMADA = "CONFIRMADA";

    private final CitaRepository citaRepository;
    private final PacienteRepository pacienteRepository;
    private final DoctorRepository doctorRepository;

    @Override
    @Transactional
    public Cita crear(Cita cita) {
        if (cita.getPaciente() == null || cita.getPaciente().getIdPaciente() == null) {
            throw new IllegalArgumentException("El paciente es obligatorio.");
        }
        if (cita.getDoctor() == null || cita.getDoctor().getIdDoctor() == null) {
            throw new IllegalArgumentException("El doctor es obligatorio.");
        }

        Paciente paciente = pacienteRepository.findById(cita.getPaciente().getIdPaciente())
                .orElseThrow(() -> new NoSuchElementException("Paciente no encontrado."));
        Doctor doctor = doctorRepository.findById(cita.getDoctor().getIdDoctor())
                .orElseThrow(() -> new NoSuchElementException("Doctor no encontrado."));

        cita.setPaciente(paciente);
        cita.setDoctor(doctor);

        if (Boolean.TRUE.equals(paciente.getAsegurado())) {
            // Hospital público: la consulta del asegurado es gratuita y no pasa por pago.
            cita.setMonto(BigDecimal.ZERO);
            cita.setEstado(ESTADO_CONFIRMADA);
        } else {
            BigDecimal tarifa = doctor.getEspecialidad().getMonto();
            if (tarifa == null || tarifa.signum() <= 0) {
                throw new IllegalArgumentException("La especialidad no tiene una tarifa registrada.");
            }
            cita.setMonto(tarifa);
            cita.setEstado(ESTADO_PENDIENTE);
        }

        return citaRepository.save(cita);
    }

    @Override
    public List<Cita> obtenerPorPaciente(Integer idPaciente) {
        return citaRepository.findByPaciente_IdPaciente(idPaciente);
    }

    @Override
    public void eliminarCita(Integer idCita) {

    }
}
