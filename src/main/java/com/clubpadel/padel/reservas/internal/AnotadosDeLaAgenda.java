package com.clubpadel.padel.reservas.internal;

import com.clubpadel.padel.agenda.ReservasDeLaAgenda;
import com.clubpadel.padel.reservas.EstadoReserva;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** El módulo reservas le contesta a la agenda cuántos socios hay anotados en cada clase. */
@Component
class AnotadosDeLaAgenda implements ReservasDeLaAgenda {

    private final ReservaRepository reservas;

    AnotadosDeLaAgenda(ReservaRepository reservas) {
        this.reservas = reservas;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<LocalDate, Long> anotadosPorFecha(Long idAgenda, LocalDate desde) {
        return reservas.findByIdAgendaAndFechaClaseGreaterThanEqualAndEstadoNot(idAgenda, desde, EstadoReserva.CANCELADA)
                .stream()
                .collect(Collectors.groupingBy(Reserva::getFechaClase, TreeMap::new, Collectors.counting()));
    }
}
