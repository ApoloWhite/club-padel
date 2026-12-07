package com.clubpadel.padel.planes;

import java.math.BigDecimal;

/** Lo que carga el admin al crear o editar un plan. */
public record DatosPlan(String nombre, String descripcion, int cantidadPases, int diasVigencia,
                        int horasLimiteCancelacion, BigDecimal precio) {
}
