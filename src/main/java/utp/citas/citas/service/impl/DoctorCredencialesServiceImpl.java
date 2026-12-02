package utp.citas.citas.service.impl;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utp.citas.citas.model.Doctor;
import utp.citas.citas.repository.DoctorRepository;
import utp.citas.citas.service.DoctorCredencialesService;

import java.util.NoSuchElementException;

@Service
public class DoctorCredencialesServiceImpl implements DoctorCredencialesService {

    private static final int MIN = 8;
    private static final int MAX = 50;

    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;

    public DoctorCredencialesServiceImpl(DoctorRepository doctorRepository, PasswordEncoder passwordEncoder) {
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public Doctor login(String correo, String password) {
        final String error = "Correo o contraseña incorrectos.";
        if (correo == null || correo.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException(error);
        }
        Doctor doctor = doctorRepository.findByCorreoIgnoreCase(correo.trim())
                .orElseThrow(() -> new IllegalArgumentException(error));
        if (doctor.getPassword() == null || !passwordEncoder.matches(password, doctor.getPassword())) {
            throw new IllegalArgumentException(error);
        }
        if (!Boolean.TRUE.equals(doctor.getActivo())) {
            throw new IllegalArgumentException(error);
        }
        return doctor;
    }

    @Override
    @Transactional
    public void cambiarPassword(Integer idDoctor, String actual, String nueva) {
        Doctor doctor = doctorRepository.findById(idDoctor)
                .orElseThrow(() -> new NoSuchElementException("Doctor no encontrado con id: " + idDoctor));

        if (doctor.getPassword() == null || !passwordEncoder.matches(actual, doctor.getPassword())) {
            throw new IllegalArgumentException("La contraseña actual no es correcta.");
        }
        validarFortaleza(nueva);
        if (passwordEncoder.matches(nueva, doctor.getPassword())) {
            throw new IllegalArgumentException("La nueva contraseña debe ser distinta de la actual.");
        }

        doctor.setPassword(passwordEncoder.encode(nueva));
        doctor.setDebeCambiarPassword(false);
        doctorRepository.save(doctor);
    }

    /** Mismas reglas que el registro de pacientes. */
    private void validarFortaleza(String p) {
        boolean ok = p.length() >= MIN && p.length() <= MAX
                && p.chars().anyMatch(Character::isUpperCase)
                && p.chars().anyMatch(Character::isLowerCase)
                && p.chars().anyMatch(Character::isDigit)
                && p.chars().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c));
        if (!ok) {
            throw new IllegalArgumentException("La nueva contraseña debe tener entre " + MIN + " y " + MAX
                    + " caracteres, con mayúscula, minúscula, número y símbolo.");
        }
    }
}
