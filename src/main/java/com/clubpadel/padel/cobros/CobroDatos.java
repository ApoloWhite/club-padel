package com.clubpadel.padel.cobros;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CobroDatos(Long codigoCobro, Long idSocio, Long idPlanActual, Long codigoPlan,
                         LocalDateTime fechaHoraCobro, String descripcion, BigDecimal montoTotal,
                         int cantidadCuotas, boolean anulado, BigDecimal saldo, List<CuotaDatos> cuotas) {
}
