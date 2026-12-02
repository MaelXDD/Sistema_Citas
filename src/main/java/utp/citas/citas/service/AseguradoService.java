package utp.citas.citas.service;

import utp.citas.citas.model.Paciente;

import java.util.List;

/** Validación de la condición de asegurado: solo la hace el administrador. */
public interface AseguradoService {

    /**
     * Busca pacientes por DNI (prefijo) o por nombre/apellido (contiene). Sin texto, devuelve los primeros.
     * El resultado se limita a 50 filas y no incluye cuentas ADMIN.
     */
    List<Paciente> buscar(String texto);

    /**
     * Marca o quita la condición de asegurado. Al quitarla se borran tipo y número de seguro.
     * Solo afecta a las citas nuevas: las ya creadas conservan su monto.
     *
     * @throws java.util.NoSuchElementException paciente inexistente (404)
     * @throws IllegalArgumentException         tipo (máx. 20) o número (máx. 30) demasiado largo (400)
     */
    Paciente actualizar(Integer idPaciente, boolean asegurado, String tipoSeguro, String nroSeguro);
}
