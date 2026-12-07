package com.clubpadel.padel.profesores.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Un bloque de trabajo de un profesor: "lunes de 08:00 a 12:00".
 * Es @Embeddable: no tiene id propio, vive dentro del profesor
 * y se guarda en la tabla disponibilidad_profesor.
 */
@Embeddable
public class Disponibilidad {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 9)
    private DayOfWeek diaSemana;

    @Column(nullable = false)
    private LocalTime horaDesde;

    @Column(nullable = false)
    private LocalTime horaHasta;

    protected Disponibilidad() {
    }

    public Disponibilidad(DayOfWeek diaSemana, LocalTime horaDesde, LocalTime horaHasta) {
        this.diaSemana = diaSemana;
        this.horaDesde = horaDesde;
        this.horaHasta = horaHasta;
    }

    /** ¿Este bloque cubre entero el horario pedido? */
    public boolean cubre(DayOfWeek dia, LocalTime desde, LocalTime hasta) {
        return diaSemana == dia && !desde.isBefore(horaDesde) && !hasta.isAfter(horaHasta);
    }

    /** ¿Se pisa con otro bloque del mismo día? */
    public boolean seSuperponeCon(Disponibilidad otra) {
        return diaSemana == otra.diaSemana
                && horaDesde.isBefore(otra.horaHasta) && otra.horaDesde.isBefore(horaHasta);
    }

    public DayOfWeek getDiaSemana() { return diaSemana; }
    public LocalTime getHoraDesde() { return horaDesde; }
    public LocalTime getHoraHasta() { return horaHasta; }

    // Dos bloques son "el mismo" si coinciden día y hora de inicio (la clave de la tabla).
    @Override
    public boolean equals(Object o) {
        return o instanceof Disponibilidad d && diaSemana == d.diaSemana && horaDesde.equals(d.horaDesde);
    }

    @Override
    public int hashCode() {
        return Objects.hash(diaSemana, horaDesde);
    }
}
