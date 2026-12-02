package utp.citas.citas.controller;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import utp.citas.citas.model.CambioEstadoRequest;
import utp.citas.citas.model.CitaDiaDTO;
import utp.citas.citas.security.UsuarioAutenticado;
import utp.citas.citas.service.CitaDiaService;

import java.time.LocalDate;
import java.util.List;

/**
 * Citas del día para el administrador. Protegido en SecurityConfig: solo ROLE_ADMIN.
 *
 * <p><b>Base URL:</b> /api/admin/citas</p>
 */
@RestController
@RequestMapping("/api/admin/citas")
public class AdminCitaController {

    private final CitaDiaService citaDiaService;

    public AdminCitaController(CitaDiaService citaDiaService) {
        this.citaDiaService = citaDiaService;
    }

    /** Citas del día de todos los doctores; sin fecha usa hoy (hora de Lima). */
    @GetMapping
    public ResponseEntity<List<CitaDiaDTO>> citasDelDia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) Integer doctor,
            @RequestParam(required = false) String estado) {
        return ResponseEntity.ok(citaDiaService.listarDelDia(fecha, doctor, estado));
    }

    /** Cambia el estado de una cita; una transición inválida responde 409. */
    @PatchMapping("/{id}/estado")
    public ResponseEntity<CitaDiaDTO> cambiarEstado(
            @PathVariable Integer id,
            @Valid @RequestBody CambioEstadoRequest body,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return ResponseEntity.ok(citaDiaService.cambiarEstado(id, body.estado(), actor));
    }
}
