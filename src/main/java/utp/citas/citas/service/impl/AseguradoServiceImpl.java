package utp.citas.citas.service.impl;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utp.citas.citas.model.Paciente;
import utp.citas.citas.repository.PacienteRepository;
import utp.citas.citas.service.AseguradoService;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class AseguradoServiceImpl implements AseguradoService {

    private static final int MAX_RESULTADOS = 50;
    private static final int MAX_TIPO = 20;
    private static final int MAX_NRO = 30;

    private final PacienteRepository pacienteRepository;

    public AseguradoServiceImpl(PacienteRepository pacienteRepository) {
        this.pacienteRepository = pacienteRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Paciente> buscar(String texto) {
        // Se quitan los comodines de LIKE para que el texto se busque tal cual.
        String q = texto == null ? "" : texto.trim().replace("%", "").replace("_", "");
        PageRequest pagina = PageRequest.of(0, MAX_RESULTADOS);
        return q.isEmpty()
                ? pacienteRepository.listarPacientes(pagina)
                : pacienteRepository.buscarPacientes(q, pagina);
    }

    @Override
    @Transactional
    public Paciente actualizar(Integer idPaciente, boolean asegurado, String tipoSeguro, String nroSeguro) {
        Paciente paciente = pacienteRepository.findById(idPaciente)
                .orElseThrow(() -> new NoSuchElementException("Paciente no encontrado con id: " + idPaciente));

        String tipo = limpiar(tipoSeguro);
        String nro = limpiar(nroSeguro);
        if (tipo != null && tipo.length() > MAX_TIPO) {
            throw new IllegalArgumentException("El tipo de seguro no puede superar " + MAX_TIPO + " caracteres.");
        }
        if (nro != null && nro.length() > MAX_NRO) {
            throw new IllegalArgumentException("El número de seguro no puede superar " + MAX_NRO + " caracteres.");
        }

        paciente.setAsegurado(asegurado);
        paciente.setTipoSeguro(asegurado ? tipo : null);
        paciente.setNroSeguro(asegurado ? nro : null);
        return pacienteRepository.save(paciente);
    }

    private String limpiar(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}

