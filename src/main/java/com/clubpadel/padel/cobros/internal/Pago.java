package com.clubpadel.padel.cobros.internal;

import com.clubpadel.padel.cobros.MedioPago;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Una cuota de un cobro. Sin fechaPago = todavía no se pagó. */
@Entity
@Table(name = "pago")
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idPago;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codigo_cobro")
    private Cobro cobro;

    @Column(nullable = false)
    private int numeroCuota;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false)
    private LocalDate fechaVencimientoCuota;

    private LocalDateTime fechaPago;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private MedioPago medioPago;

    private Long idUsuarioCajero;

    protected Pago() {
    }

    Pago(Cobro cobro, int numeroCuota, BigDecimal monto, LocalDate fechaVencimientoCuota) {
        this.cobro = cobro;
        this.numeroCuota = numeroCuota;
        this.monto = monto;
        this.fechaVencimientoCuota = fechaVencimientoCuota;
    }

    public void pagar(MedioPago medio, Long idCajero, LocalDateTime cuando) {
        if (estaPagado()) {
            throw new ReglaNegocioException("La cuota " + numeroCuota + " ya está pagada.");
        }
        if (medio == null) {
            throw new ReglaNegocioException("Elegí el medio de pago.");
        }
        this.medioPago = medio;
        this.idUsuarioCajero = idCajero;
        this.fechaPago = cuando;
    }

    public boolean estaPagado() {
        return fechaPago != null;
    }

    /** Vencida = sin pagar y con la fecha de vencimiento ya pasada. */
    public boolean estaVencida(LocalDate hoy) {
        return !estaPagado() && fechaVencimientoCuota.isBefore(hoy);
    }

    public Long getIdPago() { return idPago; }
    public Cobro getCobro() { return cobro; }
    public int getNumeroCuota() { return numeroCuota; }
    public BigDecimal getMonto() { return monto; }
    public LocalDate getFechaVencimientoCuota() { return fechaVencimientoCuota; }
    public LocalDateTime getFechaPago() { return fechaPago; }
    public MedioPago getMedioPago() { return medioPago; }
    public Long getIdUsuarioCajero() { return idUsuarioCajero; }
}
