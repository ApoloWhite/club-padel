package com.clubpadel.padel.agenda;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Una clase concreta: una agenda en una fecha ("lunes 8/12 de 18:00 a 19:30"). */
public record ClaseDatos(Long idAgenda, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, int cupo,
                         Long idProfesor, String profesor) {

    /** idProfesor es null cuando la clase todavía no tiene profesor. */
    public boolean tieneProfesor() {
        return idProfesor != null;
    }

    public LocalDateTime inicio() {
        return LocalDateTime.of(fecha, horaInicio);
    }
}
