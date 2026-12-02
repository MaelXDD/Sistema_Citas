package utp.citas.citas.model;

import jakarta.validation.constraints.NotBlank;

/** Cuerpo de PATCH /api/admin/citas/{id}/estado: {"estado": "CONFIRMADA"}. */
public record CambioEstadoRequest(
        @NotBlank(message = "El estado es obligatorio.") String estado
) {
}
