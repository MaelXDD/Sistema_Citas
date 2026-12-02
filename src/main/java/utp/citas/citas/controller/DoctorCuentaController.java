package utp.citas.citas.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import utp.citas.citas.model.CambioPasswordRequest;
import utp.citas.citas.security.UsuarioAutenticado;
import utp.citas.citas.service.DoctorCredencialesService;

import java.util.Map;

/** Cuenta del doctor autenticado. Protegido por /api/doctor/** (solo ROLE_DOCTOR). El id sale del token. */
@RestController
@RequestMapping("/api/doctor")
public class DoctorCuentaController {

    private final DoctorCredencialesService credencialesService;

    public DoctorCuentaController(DoctorCredencialesService credencialesService) {
        this.credencialesService = credencialesService;
    }

    /** Cambia la contraseña (también el cambio obligatorio del primer ingreso). */
    @PostMapping("/password")
    public ResponseEntity<Map<String, String>> cambiarPassword(@Valid @RequestBody CambioPasswordRequest body,
                                                               @AuthenticationPrincipal UsuarioAutenticado doctor) {
        credencialesService.cambiarPassword(doctor.id(), body.actual(), body.nueva());
        return ResponseEntity.ok(Map.of("mensaje", "Contraseña actualizada."));
    }
}
