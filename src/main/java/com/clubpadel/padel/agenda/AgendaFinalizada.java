package com.clubpadel.padel.agenda;

import java.time.LocalDate;

/** Evento: "esta agenda ya no tiene clases después de ultimaFecha". */
public record AgendaFinalizada(Long idAgenda, LocalDate ultimaFecha) {
}
