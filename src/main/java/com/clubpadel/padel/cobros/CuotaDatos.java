package com.clubpadel.padel.cobros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record CuotaDatos(Long idPago, Long codigoCobro, int numeroCuota, int cantidadCuotas, BigDecimal monto,
                         LocalDate fechaVencimientoCuota, LocalDateTime fechaPago, MedioPago medioPago,
                         boolean vencida, Long idSocio) {

    public boolean pagada() {
        return fechaPago != null;
    }
}
