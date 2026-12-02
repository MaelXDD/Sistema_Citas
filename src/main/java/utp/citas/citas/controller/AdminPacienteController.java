package utp.citas.citas.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utp.citas.citas.model.AseguradoRequest;
import utp.citas.citas.model.PacienteAdminDTO;
import utp.citas.citas.service.AseguradoService;

import java.util.List;

/**
 * Validación de asegurados. Protegido por /api/admin/** (solo ROLE_ADMIN).
 * El paciente no puede declararse asegurado: ni el registro ni su perfil aceptan esos campos.
 *
 * <p><b>Base URL:</b> /api/admin/pacientes</p>
 */
@RestController
@RequestMapping("/api/admin/pacientes")
public class AdminPacienteController {

    private final AseguradoService aseguradoService;

    public AdminPacienteController(AseguradoService aseguradoService) {
        this.aseguradoService = aseguradoService;
    }

    /** Busca por DNI o nombre (máx. 50 resultados). */
    @GetMapping
    public ResponseEntity<List<PacienteAdminDTO>> buscar(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(aseguradoService.buscar(q).stream().map(PacienteAdminDTO::de).toList());
    }

    /** Valida o quita la condición de asegurado (con tipo y número de seguro opcionales). */
    @PatchMapping("/{id}/asegurado")
    public ResponseEntity<PacienteAdminDTO> asegurado(@PathVariable Integer id,
                                                      @Valid @RequestBody AseguradoRequest body) {
        return ResponseEntity.ok(PacienteAdminDTO.de(
                aseguradoService.actualizar(id, body.asegurado(), body.tipoSeguro(), body.nroSeguro())));
    }
}
