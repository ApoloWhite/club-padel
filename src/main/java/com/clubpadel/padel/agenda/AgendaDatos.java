package com.clubpadel.padel.agenda;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public record AgendaDatos(Long idAgenda, Long idProfesor, String profesor, DayOfWeek diaSemana,
                          LocalTime horaInicio, LocalTime horaFin, int cupo,
                          LocalDate fechaDesde, LocalDate fechaHasta) {

    /** idProfesor es null cuando la clase todavía no tiene profesor. */
    public boolean tieneProfesor() {
        return idProfesor != null;
    }
}
