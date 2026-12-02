package utp.citas.citas.model;

import jakarta.validation.constraints.NotNull;

/** Cuerpo de PATCH /api/admin/pacientes/{id}/asegurado. */
public record AseguradoRequest(
        @NotNull(message = "Indica si el paciente es asegurado.") Boolean asegurado,
        String tipoSeguro,
        String nroSeguro
) {
}
