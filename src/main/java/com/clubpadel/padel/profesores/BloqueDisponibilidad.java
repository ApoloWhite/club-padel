package com.clubpadel.padel.profesores;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record BloqueDisponibilidad(DayOfWeek diaSemana, LocalTime horaDesde, LocalTime horaHasta) {
}
