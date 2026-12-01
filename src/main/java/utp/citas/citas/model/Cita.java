package utp.citas.citas.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;


@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "citas")
public class Cita {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cita")
    private Integer idCita;

    @NotNull(message = "El paciente es obligatorio")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_paciente", nullable = false)
    private Paciente paciente;

    @NotNull(message = "El doctor es obligatorio")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_doctor", nullable = false)
    private Doctor doctor;

    @NotNull(message = "La fecha de cita es obligatoria")
    @Column(name = "fecha_cita", nullable = false)
    private LocalDate fechaCita;

    @NotNull(message = "La hora de cita es obligatoria")
    @Column(name = "hora_cita", nullable = false)
    private LocalTime horaCita;

    @Column(name = "motivo", columnDefinition = "TEXT")
    private String motivo;

    // Valores válidos: 'PENDIENTE', 'CONFIRMADA', 'CANCELADA', 'COMPLETADA'
    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "PENDIENTE";

    // Precio fijado al reservar (0 si el paciente es asegurado). Lo calcula el servidor:
    // READ_ONLY hace que Jackson ignore el valor si llega en un JSON.
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "monto", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto = BigDecimal.ZERO;

    // Momento en que el doctor (o el admin) marcó la cita como COMPLETADA.
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "fecha_atencion")
    private LocalDateTime fechaAtencion;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
