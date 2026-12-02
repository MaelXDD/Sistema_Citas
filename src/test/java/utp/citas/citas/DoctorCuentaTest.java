package utp.citas.citas;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.fasterxml.jackson.annotation.JsonProperty;

import utp.citas.citas.model.Doctor;
import utp.citas.citas.model.Especialidad;
import utp.citas.citas.repository.CitaRepository;
import utp.citas.citas.repository.DoctorRepository;
import utp.citas.citas.repository.EspecialidadRepository;
import utp.citas.citas.repository.HorarioRepository;
import utp.citas.citas.service.impl.DoctorServiceImpl;

/** Doctor como usuario: contraseña inicial = DNI con hash, y la contraseña nunca sale en el JSON. */
@ExtendWith(MockitoExtension.class)
class DoctorCuentaTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private EspecialidadRepository especialidadRepository;
    @Mock private HorarioRepository horarioRepository;
    @Mock private CitaRepository citaRepository;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void crearDoctor_fijaPasswordIgualAlDniConHash_yExigeCambio() {
        DoctorServiceImpl service = new DoctorServiceImpl(
                doctorRepository, especialidadRepository, horarioRepository, citaRepository, encoder);

        Especialidad esp = new Especialidad();
        esp.setIdEspecialidad(2);
        Doctor entrada = new Doctor();
        entrada.setDni("87654321");
        entrada.setCorreo("nuevo@hospital.pe");
        entrada.setEspecialidad(esp);
        // Lo que mande el cliente se descarta
        entrada.setPassword("claveDelCliente");
        entrada.setRol("ADMIN");
        entrada.setDebeCambiarPassword(false);

        when(doctorRepository.findByDni("87654321")).thenReturn(Optional.empty());
        when(doctorRepository.existsByCorreo("nuevo@hospital.pe")).thenReturn(false);
        when(especialidadRepository.findById(2)).thenReturn(Optional.of(esp));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(i -> i.getArgument(0));

        service.crear(entrada);

        ArgumentCaptor<Doctor> guardado = ArgumentCaptor.forClass(Doctor.class);
        verify(doctorRepository).save(guardado.capture());
        Doctor d = guardado.getValue();
        assertNotEquals("87654321", d.getPassword(), "no debe guardarse en texto plano");
        assertTrue(encoder.matches("87654321", d.getPassword()));
        assertEquals("DOCTOR", d.getRol());
        assertTrue(d.getDebeCambiarPassword());
    }

    @Test
    void passwordDelDoctor_esWriteOnly_yNoSeSerializa() throws Exception {
        Field password = Doctor.class.getDeclaredField("password");
        JsonProperty anotacion = password.getAnnotation(JsonProperty.class);
        assertNotNull(anotacion);
        assertEquals(JsonProperty.Access.WRITE_ONLY, anotacion.access());
    }

    @Test
    void rolYCambioObligatorio_sonSoloLectura_paraElCliente() throws Exception {
        for (String campo : new String[]{"rol", "debeCambiarPassword"}) {
            JsonProperty anotacion = Doctor.class.getDeclaredField(campo).getAnnotation(JsonProperty.class);
            assertNotNull(anotacion, campo);
            assertEquals(JsonProperty.Access.READ_ONLY, anotacion.access(), campo);
        }
    }

    @Test
    void toStringDelDoctor_noIncluyeElHash() {
        Doctor d = new Doctor();
        d.setPassword("$2a$10$hashSecretoDeEjemplo");
        assertFalse(d.toString().contains("hashSecretoDeEjemplo"));
    }
}
