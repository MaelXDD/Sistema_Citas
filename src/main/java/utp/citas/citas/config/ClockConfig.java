package utp.citas.citas.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Reloj de la aplicación con la zona de Lima. Render corre en UTC: entre las 19:00 y las 23:59
 * de Lima la fecha del servidor ya sería la del día siguiente, así que "hoy" se calcula siempre
 * con este reloj (y los tests lo reemplazan por uno fijo).
 */
@Configuration
public class ClockConfig {

    public static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    @Bean
    public Clock clock() {
        return Clock.system(ZONA_LIMA);
    }
}
