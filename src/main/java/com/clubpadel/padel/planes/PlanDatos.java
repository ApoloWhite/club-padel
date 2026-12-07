package com.clubpadel.padel.planes;

import java.math.BigDecimal;

public record PlanDatos(Long codigoPlan, String nombre, String descripcion, int cantidadPases,
                        int diasVigencia, int horasLimiteCancelacion, BigDecimal precio, boolean activo) {
}
