package com.clubpadel.padel.reservas;

import java.time.LocalDate;
import java.time.LocalTime;

/** Una reserva lista para mostrar en pantalla. */
public record ReservaDatos(Long idReserva, Long idSocio, Long idAgenda, LocalDate fechaClase, LocalTime horaInicio,
                           LocalTime horaFin, String profesor, EstadoReserva estado,
                           boolean cancelable, boolean devuelvePaseSiCancela) {
}
