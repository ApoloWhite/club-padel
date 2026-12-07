package com.clubpadel.padel.compartido;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Un único reloj para todo el sistema, con la hora de Argentina.
 * Los servicios piden la fecha con LocalDate.now(reloj): así, en las pruebas,
 * se puede reemplazar por un reloj fijo y probar "qué pasa a las 17:59".
 */
@Configuration
class ConfiguracionReloj {

    @Bean
    Clock reloj(@Value("${app.zona-horaria}") String zonaHoraria) {
        return Clock.system(ZoneId.of(zonaHoraria));
    }
}
