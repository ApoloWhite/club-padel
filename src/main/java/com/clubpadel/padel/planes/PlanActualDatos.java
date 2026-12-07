package com.clubpadel.padel.planes;

import java.time.LocalDate;

public record PlanActualDatos(Long idPlanActual, Long idSocio, Long codigoPlan, String nombrePlan,
                              int pasesTotales, int pasesUsados, LocalDate fechaInicio,
                              LocalDate fechaVencimiento, boolean anulado, boolean vigenteHoy,
                              int horasLimiteCancelacion) {

    public int pasesRestantes() {
        return pasesTotales - pasesUsados;
    }
}
