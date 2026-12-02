package utp.citas.citas;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import utp.citas.citas.model.Doctor;
import utp.citas.citas.repository.DoctorRepository;
import utp.citas.citas.service.impl.DoctorCredencialesServiceImpl;

/** Cambio de contraseña del doctor: valida la actual, exige una nueva fuerte y apaga el cambio obligatorio. */
@ExtendWith(MockitoExtension.class)
class DoctorCredencialesServiceTest {

    @Mock
    private DoctorRepository doctorRepository;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private DoctorCredencialesServiceImpl service;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        service = new DoctorCredencialesServiceImpl(doctorRepository, encoder);
        doctor = new Doctor();
        doctor.setIdDoctor(5);
        doctor.setPassword(encoder.encode("12345678")); // contraseña inicial = DNI
        doctor.setDebeCambiarPassword(true);
    }

    @Test
    void cambioCorrecto_guardaHashNuevo_yApagaElCambioObligatorio() {
        when(doctorRepository.findById(5)).thenReturn(Optional.of(doctor));

        service.cambiarPassword(5, "12345678", "Nueva123!");

        assertTrue(encoder.matches("Nueva123!", doctor.getPassword()));
        assertFalse(doctor.getDebeCambiarPassword());
        verify(doctorRepository).save(doctor);
    }

    @Test
    void passwordActualIncorrecta_lanzaIllegalArgument_ySinGuardar() {
        when(doctorRepository.findById(5)).thenReturn(Optional.of(doctor));

        assertThrows(IllegalArgumentException.class, () -> service.cambiarPassword(5, "otra", "Nueva123!"));
        assertTrue(doctor.getDebeCambiarPassword());
        verify(doctorRepository, never()).save(any(Doctor.class));
    }

    @Test
    void passwordNuevaDebil_lanzaIllegalArgument() {
        when(doctorRepository.findById(5)).thenReturn(Optional.of(doctor));

        for (String debil : new String[]{"corta1!", "sinmayuscula1!", "SINMINUSCULA1!", "SinNumero!!", "SinSimbolo12", "A1!a" + "x".repeat(60)}) {
            assertThrows(IllegalArgumentException.class, () -> service.cambiarPassword(5, "12345678", debil), debil);
        }
        verify(doctorRepository, never()).save(any(Doctor.class));
    }

    @Test
    void passwordNuevaIgualALaActual_lanzaIllegalArgument() {
        doctor.setPassword(encoder.encode("Actual123!"));
        when(doctorRepository.findById(5)).thenReturn(Optional.of(doctor));

        assertThrows(IllegalArgumentException.class, () -> service.cambiarPassword(5, "Actual123!", "Actual123!"));
        verify(doctorRepository, never()).save(any(Doctor.class));
    }

    @Test
    void doctorInexistente_lanzaNoSuchElement() {
        when(doctorRepository.findById(9)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> service.cambiarPassword(9, "a", "Nueva123!"));
    }

    // ─── login ───────────────────────────────────────────────────────────────

    @Test
    void loginCorrecto_devuelveAlDoctor() {
        doctor.setActivo(true);
        when(doctorRepository.findByCorreoIgnoreCase("doc@hospital.pe")).thenReturn(Optional.of(doctor));

        Doctor resultado = service.login("  doc@hospital.pe ", "12345678");

        assertSame(doctor, resultado);
    }

    @Test
    void loginConPasswordIncorrecta_lanzaIllegalArgument() {
        doctor.setActivo(true);
        when(doctorRepository.findByCorreoIgnoreCase("doc@hospital.pe")).thenReturn(Optional.of(doctor));

        assertThrows(IllegalArgumentException.class, () -> service.login("doc@hospital.pe", "otra"));
    }

    @Test
    void loginConCorreoInexistente_dalElMismoMensajeQueUnaPasswordIncorrecta() {
        doctor.setActivo(true);
        when(doctorRepository.findByCorreoIgnoreCase("doc@hospital.pe")).thenReturn(Optional.of(doctor));
        when(doctorRepository.findByCorreoIgnoreCase("nadie@hospital.pe")).thenReturn(Optional.empty());

        var sinCorreo = assertThrows(IllegalArgumentException.class, () -> service.login("nadie@hospital.pe", "12345678"));
        var sinClave = assertThrows(IllegalArgumentException.class, () -> service.login("doc@hospital.pe", "otra"));

        assertEquals(sinCorreo.getMessage(), sinClave.getMessage());
    }

    @Test
    void loginDeDoctorInactivo_lanzaIllegalArgument() {
        doctor.setActivo(false);
        when(doctorRepository.findByCorreoIgnoreCase("doc@hospital.pe")).thenReturn(Optional.of(doctor));

        assertThrows(IllegalArgumentException.class, () -> service.login("doc@hospital.pe", "12345678"));
    }

    @Test
    void loginConCamposVacios_lanzaIllegalArgument_sinConsultarLaBd() {
        assertThrows(IllegalArgumentException.class, () -> service.login(null, "x"));
        assertThrows(IllegalArgumentException.class, () -> service.login("a@b.pe", " "));
        verifyNoInteractions(doctorRepository);
    }
}
