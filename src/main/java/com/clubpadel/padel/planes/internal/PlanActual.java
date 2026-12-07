package com.clubpadel.padel.planes.internal;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * El plan que compró (o recibió de regalo) un socio, con sus pases.
 * Las reglas de los pases viven acá adentro: nadie puede dejar pasesUsados
 * en un valor inválido porque solo se cambia con usarPase() y devolverPases().
 */
@Entity
@Table(name = "plan_actual")
public class PlanActual {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idPlanActual;

    @Column(nullable = false)
    private Long idSocio;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codigo_plan")
    private Plan plan;

    @Column(nullable = false)
    private int pasesTotales;

    @Column(nullable = false)
    private int pasesUsados;

    @Column(nullable = false)
    private LocalDate fechaInicio;

    @Column(nullable = false)
    private LocalDate fechaVencimiento;

    @Column(nullable = false)
    private boolean anulado;

    protected PlanActual() {
    }

    /** Copia los pases del plan y calcula el vencimiento: fechaInicio + diasVigencia. */
    public PlanActual(Long idSocio, Plan plan, LocalDate fechaInicio) {
        this.idSocio = idSocio;
        this.plan = plan;
        this.pasesTotales = plan.getCantidadPases();
        this.pasesUsados = 0;
        this.fechaInicio = fechaInicio;
        this.fechaVencimiento = fechaInicio.plusDays(plan.getDiasVigencia());
        this.anulado = false;
    }

    public int getPasesRestantes() {
        return pasesTotales - pasesUsados;
    }

    /** Sirve para una clase en esa fecha: no anulado, dentro de las fechas y con pases. */
    public boolean esVigenteEn(LocalDate fecha) {
        return !anulado
                && !fecha.isBefore(fechaInicio)
                && !fecha.isAfter(fechaVencimiento)
                && getPasesRestantes() > 0;
    }

    public void usarPase() {
        if (anulado) {
            throw new ReglaNegocioException("El plan está anulado.");
        }
        if (getPasesRestantes() <= 0) {
            throw new ReglaNegocioException("No te quedan pases en tu plan.");
        }
        pasesUsados++;
    }

    public void devolverPases(int cantidad) {
        if (cantidad <= 0 || cantidad > pasesUsados) {
            throw new ReglaNegocioException("Se pueden devolver entre 1 y " + pasesUsados + " pases.");
        }
        pasesUsados -= cantidad;
    }

    public void anular() {
        this.anulado = true;
    }

    public Long getIdPlanActual() { return idPlanActual; }
    public Long getIdSocio() { return idSocio; }
    public Plan getPlan() { return plan; }
    public int getPasesTotales() { return pasesTotales; }
    public int getPasesUsados() { return pasesUsados; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public boolean isAnulado() { return anulado; }
}
