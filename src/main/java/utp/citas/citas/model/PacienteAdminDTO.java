package utp.citas.citas.model;

/** Paciente tal como lo ve el admin en la sección de validación de asegurados. */
public record PacienteAdminDTO(
        Integer idPaciente,
        String nombres,
        String apellidos,
        String dni,
        String correo,
        String telefono,
        Boolean asegurado,
        String tipoSeguro,
        String nroSeguro
) {
    public static PacienteAdminDTO de(Paciente p) {
        return new PacienteAdminDTO(p.getIdPaciente(), p.getNombres(), p.getApellidos(), p.getDni(),
                p.getCorreo(), p.getTelefono(), Boolean.TRUE.equals(p.getAsegurado()),
                p.getTipoSeguro(), p.getNroSeguro());
    }
}
