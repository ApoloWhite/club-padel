package com.clubpadel.padel.reservas.internal;

import com.clubpadel.padel.reservas.ReservaService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cada minuto revisa las clases que ya empezaron y marca a los ausentes.
 * Se puede apagar con app.tareas-automaticas=false (lo hacen las pruebas).
 */
@Component
@ConditionalOnProperty(name = "app.tareas-automaticas", havingValue = "true", matchIfMissing = true)
class TareaAusentes {

    private final ReservaService reservaService;

    TareaAusentes(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    void marcarAusentes() {
        reservaService.marcarAusentes();
    }
}
