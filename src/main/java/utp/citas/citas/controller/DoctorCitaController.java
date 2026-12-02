package utp.citas.citas.controller;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import utp.citas.citas.model.CitaDiaDTO;
import utp.citas.citas.security.UsuarioAutenticado;
import utp.citas.citas.service.CitaDiaService;

import java.time.LocalDate;
import java.util.List;

/**
 * Citas del día del doctor autenticado. Protegido en SecurityConfig: solo ROLE_DOCTOR.
 * El doctor sale siempre del token, nunca de la URL.
 *
 * <p><b>Base URL:</b> /api/doctor/citas</p>
 */
@RestController
@RequestMapping("/api/doctor/citas")
public class DoctorCitaController {

    private final CitaDiaService citaDiaService;

    public DoctorCitaController(CitaDiaService citaDiaService) {
        this.citaDiaService = citaDiaService;
    }

    /** Citas del día del doctor del token; sin fecha usa hoy (hora de Lima). */
    @GetMapping
    public ResponseEntity<List<CitaDiaDTO>> misCitas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @AuthenticationPrincipal UsuarioAutenticado doctor) {
        return ResponseEntity.ok(citaDiaService.listarDelDia(fecha, doctor.id(), null));
    }

    /**
     * Marca como COMPLETADA una cita del doctor del token. Debe estar CONFIRMADA y no ser futura;
     * guarda fecha_atencion. Cita ajena: 403. Transición inválida o cita futura: 409.
     */
    @PatchMapping("/{id}/completar")
    public ResponseEntity<CitaDiaDTO> completar(@PathVariable Integer id,
                                                @AuthenticationPrincipal UsuarioAutenticado doctor) {
        return ResponseEntity.ok(citaDiaService.cambiarEstado(id, "COMPLETADA", doctor));
    }
}
