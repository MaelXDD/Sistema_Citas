package utp.citas.citas.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import utp.citas.citas.model.Paciente;

import java.util.List;
import java.util.Optional;

@Repository
public interface PacienteRepository extends JpaRepository<Paciente, Integer> {
    Optional<Paciente> findByCorreo(String correo);
    Optional<Paciente> findByDni(String dni);
    boolean existsByCorreo(String correo);

    // ─── Validación de asegurados (admin) ────────────────────────────────────

    @Query("SELECT p FROM Paciente p WHERE p.rol = 'PACIENTE' ORDER BY p.apellidos, p.nombres")
    List<Paciente> listarPacientes(Pageable pageable);

    @Query("""
        SELECT p FROM Paciente p
        WHERE p.rol = 'PACIENTE'
          AND (p.dni LIKE CONCAT(:q, '%')
               OR LOWER(CONCAT(p.nombres, ' ', p.apellidos)) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY p.apellidos, p.nombres
    """)
    List<Paciente> buscarPacientes(@Param("q") String q, Pageable pageable);
}
