package utp.citas.citas.model;

import jakarta.validation.constraints.NotBlank;

/** Cuerpo de POST /api/doctor/password. */
public record CambioPasswordRequest(
        @NotBlank(message = "La contraseña actual es obligatoria.") String actual,
        @NotBlank(message = "La nueva contraseña es obligatoria.") String nueva
) {
}
