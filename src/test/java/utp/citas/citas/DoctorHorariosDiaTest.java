package utp.citas.citas;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import utp.citas.citas.model.Doctor;
import utp.citas.citas.model.Horario;
import utp.citas.citas.repository.CitaRepository;
import utp.citas.citas.repository.DoctorRepository;
import utp.citas.citas.repository.EspecialidadRepository;
import utp.citas.citas.repository.HorarioRepository;
import utp.citas.citas.service.impl.DoctorServiceImpl;

/** La BD guarda los días como 'Lunes', 'Miércoles'...: la consulta por día debe normalizar la entrada. */
@ExtendWith(MockitoExtension.class)
class DoctorHorariosDiaTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private EspecialidadRepository especialidadRepository;
    @Mock private HorarioRepository horarioRepository;
    @Mock private CitaRepository citaRepository;

    private DoctorServiceImpl service() {
        return new DoctorServiceImpl(doctorRepository, especialidadRepository, horarioRepository,
                citaRepository, new BCryptPasswordEncoder());
    }

    @Test
    void aceptaMayusculasMinusculasYSinTildes_yConsultaConElValorDeLaBd() {
        when(doctorRepository.findById(5)).thenReturn(Optional.of(new Doctor()));
        Horario h = new Horario();
        when(horarioRepository.findByDoctor_IdDoctorAndDiaSemanaAndActivoTrue(5, "Miércoles")).thenReturn(List.of(h));
        when(horarioRepository.findByDoctor_IdDoctorAndDiaSemanaAndActivoTrue(5, "Lunes")).thenReturn(List.of(h));

        for (String entrada : new String[]{"MIERCOLES", "miércoles", " Miercoles "}) {
            assertEquals(1, service().obtenerHorariosPorDia(5, entrada).size(), entrada);
        }
        assertEquals(1, service().obtenerHorariosPorDia(5, "LUNES").size());
    }

    @Test
    void diaInvalido_lanzaIllegalArgument() {
        when(doctorRepository.findById(5)).thenReturn(Optional.of(new Doctor()));

        assertThrows(IllegalArgumentException.class, () -> service().obtenerHorariosPorDia(5, "Funday"));
    }
}
