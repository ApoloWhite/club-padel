package com.clubpadel.padel.reservas;

import com.clubpadel.padel.agenda.ClaseDatos;

/** Una clase con sus lugares libres y si el socio ya está anotado. */
public record ClaseParaReservar(ClaseDatos clase, int libres, boolean yaReservada) {
}
