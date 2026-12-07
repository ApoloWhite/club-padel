package com.clubpadel.padel.planes.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** Pruebas unitarias: sin base de datos ni Spring, solo la lógica de los pases. */
class PlanActualTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);

    private PlanActual planDe(int pases, int dias) {
        Plan plan = new Plan(LocalDateTime.of(2026, 1, 1, 0, 0));
        plan.actualizar("Pack", null, pases, dias, 1, new BigDecimal("1000"));
        return new PlanActual(1L, plan, INICIO);
    }

    @Test
    void copiaLosPasesYCalculaElVencimiento() {
        PlanActual p = planDe(4, 30);
        assertThat(p.getPasesTotales()).isEqualTo(4);
        assertThat(p.getPasesRestantes()).isEqualTo(4);
        assertThat(p.getFechaVencimiento()).isEqualTo(INICIO.plusDays(30));
    }

    @Test
    void usarYDevolverPases() {
        PlanActual p = planDe(2, 30);
        p.usarPase();
        p.usarPase();
        assertThat(p.getPasesRestantes()).isZero();
        assertThatThrownBy(p::usarPase).isInstanceOf(ReglaNegocioException.class);
        p.devolverPases(1);
        assertThat(p.getPasesRestantes()).isEqualTo(1);
        // No se pueden devolver más pases de los que se usaron
        assertThatThrownBy(() -> p.devolverPases(5)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void vigenteSoloDentroDeSusFechasConPasesYSinAnular() {
        PlanActual p = planDe(1, 30);
        assertThat(p.esVigenteEn(INICIO)).isTrue();
        assertThat(p.esVigenteEn(INICIO.minusDays(1))).isFalse();
        assertThat(p.esVigenteEn(INICIO.plusDays(31))).isFalse();
        p.usarPase();
        assertThat(p.esVigenteEn(INICIO)).isFalse();      // sin pases
        p.devolverPases(1);
        p.anular();
        assertThat(p.esVigenteEn(INICIO)).isFalse();      // anulado
        assertThatThrownBy(p::usarPase).isInstanceOf(ReglaNegocioException.class);
    }
}
