package com.clubpadel.padel.cobros.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.clubpadel.padel.cobros.MedioPago;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CobroTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 7, 10, 0);

    private Cobro cobro(String total, int cuotas) {
        return new Cobro(1L, 1L, 1L, 1L, AHORA, "Pack 4", new BigDecimal(total), cuotas);
    }

    @Test
    void alContadoEsUnaSolaCuota() {
        Cobro c = cobro("32000", 1);
        assertThat(c.getPagos()).hasSize(1);
        assertThat(c.getPagos().getFirst().getFechaVencimientoCuota()).isEqualTo(AHORA.toLocalDate());
    }

    @Test
    void losCentavosQueSobranVanALaUltimaCuota() {
        Cobro c = cobro("100", 3);
        assertThat(c.getPagos()).extracting(Pago::getMonto)
                .containsExactly(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34"));
        // Cada cuota vence 30 días después de la anterior
        assertThat(c.getPagos().get(2).getFechaVencimientoCuota()).isEqualTo(AHORA.toLocalDate().plusDays(60));
    }

    @Test
    void elSaldoBajaAlPagarYNoSePagaDosVeces() {
        Cobro c = cobro("1000", 2);
        assertThat(c.getSaldo()).isEqualByComparingTo("1000");
        c.getPagos().getFirst().pagar(MedioPago.EFECTIVO, 1L, AHORA);
        assertThat(c.getSaldo()).isEqualByComparingTo("500");
        assertThatThrownBy(() -> c.getPagos().getFirst().pagar(MedioPago.EFECTIVO, 1L, AHORA))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void cuotaVencidaSoloSiNoEstaPagadaYPasoLaFecha() {
        Cobro c = cobro("1000", 2);
        Pago segunda = c.getPagos().get(1);
        assertThat(segunda.estaVencida(AHORA.toLocalDate().plusDays(30))).isFalse();
        assertThat(segunda.estaVencida(AHORA.toLocalDate().plusDays(31))).isTrue();
        segunda.pagar(MedioPago.DEBITO, 1L, AHORA);
        assertThat(segunda.estaVencida(AHORA.toLocalDate().plusDays(31))).isFalse();
    }

    @Test
    void noSeAceptanMasDe12Cuotas() {
        assertThatThrownBy(() -> cobro("1000", 13)).isInstanceOf(ReglaNegocioException.class);
    }
}
