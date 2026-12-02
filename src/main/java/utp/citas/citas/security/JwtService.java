package utp.citas.citas.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import utp.citas.citas.model.Paciente;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/**
 * Emite y valida el JWT (HS256) que comparten este backend y el servicio del bot (Python).
 *
 * {@code bot.jwt.secret} es obligatorio: la app no arranca sin él. El claim "rol" decide el acceso
 * (ADMIN, DOCTOR, PACIENTE) y el subject es el id de la tabla de ese rol (paciente o doctor).
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final String issuer;
    private final long ttlHoras;

    public JwtService(@Value("${bot.jwt.secret:}") String secret,
                      @Value("${bot.jwt.issuer:citas-api}") String issuer,
                      @Value("${bot.jwt.ttl-hours:8}") long ttlHoras) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        // Obligatorio: sin secreto el JWT quedaría desactivado y no habría login de doctor ni rutas protegidas.
        if (bytes.length == 0) {
            throw new IllegalStateException("bot.jwt.secret es obligatorio (mínimo 32 caracteres)");
        } else if (bytes.length < 32) {
            throw new IllegalStateException("bot.jwt.secret debe tener al menos 32 caracteres");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.issuer = issuer;
        this.ttlHoras = ttlHoras;
    }

    public boolean habilitado() {
        return key != null;
    }

    /** @return el token, o null si el servicio está desactivado. */
    public String emitir(Paciente p) {
        return emitir(p.getIdPaciente(), p.getRol(), p.getNombres());
    }

    /** Versión genérica: {@code id} es el de la tabla del rol (paciente o doctor). */
    public String emitir(Integer id, String rol, String nombre) {
        if (!habilitado()) return null;
        Instant ahora = Instant.now();
        return Jwts.builder()
                .setSubject(String.valueOf(id))
                .setIssuer(issuer)
                .setIssuedAt(Date.from(ahora))
                .setExpiration(Date.from(ahora.plusSeconds(ttlHoras * 3600)))
                .claim("rol", rol)
                .claim("nombre", nombre)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Optional<UsuarioAutenticado> validar(String token) {
        if (!habilitado() || token == null || token.isBlank()) return Optional.empty();
        try {
            Claims c = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .requireIssuer(issuer)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return Optional.of(new UsuarioAutenticado(
                    Integer.valueOf(c.getSubject()),
                    c.get("rol", String.class),
                    c.get("nombre", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
