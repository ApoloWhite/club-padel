package com.clubpadel.padel.agenda;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public record DatosAgenda(Long idProfesor, DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFin,
                          int cupo, LocalDate fechaDesde, LocalDate fechaHasta) {
}
