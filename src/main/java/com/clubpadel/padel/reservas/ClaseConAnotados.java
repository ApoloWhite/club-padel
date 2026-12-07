package com.clubpadel.padel.reservas;

import com.clubpadel.padel.agenda.ClaseDatos;
import java.util.List;

/** Lo que ve el profesor: una clase y quiénes están anotados. */
public record ClaseConAnotados(ClaseDatos clase, List<Anotado> anotados) {

    public record Anotado(Long idReserva, String socio, EstadoReserva estado) {
    }

    public long ocupados() {
        return anotados.size();
    }
}
