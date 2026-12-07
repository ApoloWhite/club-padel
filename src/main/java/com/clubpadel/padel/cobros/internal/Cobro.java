package com.clubpadel.padel.cobros.internal;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** La descripción de lo que pagó el socio. Las cuotas están en la lista de pagos. */
@Entity
@Table(name = "cobro")
public class Cobro {

    /** Cada cuota vence un mes (30 días) después de la anterior. */
    public static final int DIAS_ENTRE_CUOTAS = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long codigoCobro;

    @Column(nullable = false)
    private Long idSocio;

    @Column(nullable = false, unique = true)
    private Long idPlanActual;

    @Column(nullable = false)
    private Long codigoPlan;

    @Column(nullable = false)
    private Long idUsuarioCajero;

    @Column(nullable = false)
    private LocalDateTime fechaHoraCobro;

    @Column(nullable = false, length = 300)
    private String descripcion;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal montoTotal;

    @Column(nullable = false)
    private int cantidadCuotas;

    @Column(nullable = false)
    private boolean anulado;

    /** cascade = ALL: al guardar el cobro se guardan también sus cuotas. */
    @OneToMany(mappedBy = "cobro", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroCuota")
    private List<Pago> pagos = new ArrayList<>();

    protected Cobro() {
    }

    /**
     * Crea el cobro y sus cuotas. El total se divide en partes iguales;
     * los centavos que sobran van a la última cuota para que la suma dé exacto.
     */
    public Cobro(Long idSocio, Long idPlanActual, Long codigoPlan, Long idUsuarioCajero,
                 LocalDateTime fechaHoraCobro, String descripcion, BigDecimal montoTotal, int cantidadCuotas) {
        if (cantidadCuotas < 1 || cantidadCuotas > 12) {
            throw new ReglaNegocioException("Las cuotas tienen que ser entre 1 y 12.");
        }
        this.idSocio = idSocio;
        this.idPlanActual = idPlanActual;
        this.codigoPlan = codigoPlan;
        this.idUsuarioCajero = idUsuarioCajero;
        this.fechaHoraCobro = fechaHoraCobro;
        this.descripcion = descripcion;
        this.montoTotal = montoTotal;
        this.cantidadCuotas = cantidadCuotas;
        this.anulado = false;

        BigDecimal cuota = montoTotal.divide(BigDecimal.valueOf(cantidadCuotas), 2, RoundingMode.DOWN);
        BigDecimal ultima = montoTotal.subtract(cuota.multiply(BigDecimal.valueOf(cantidadCuotas - 1)));
        for (int numero = 1; numero <= cantidadCuotas; numero++) {
            BigDecimal monto = (numero == cantidadCuotas) ? ultima : cuota;
            var vence = fechaHoraCobro.toLocalDate().plusDays((long) DIAS_ENTRE_CUOTAS * (numero - 1));
            pagos.add(new Pago(this, numero, monto, vence));
        }
    }

    public void anular() {
        if (anulado) {
            throw new ReglaNegocioException("El cobro ya estaba anulado.");
        }
        anulado = true;
    }

    /** Lo que falta pagar: el total menos las cuotas pagadas. */
    public BigDecimal getSaldo() {
        BigDecimal pagado = pagos.stream().filter(Pago::estaPagado)
                .map(Pago::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
        return montoTotal.subtract(pagado);
    }

    public Long getCodigoCobro() { return codigoCobro; }
    public Long getIdSocio() { return idSocio; }
    public Long getIdPlanActual() { return idPlanActual; }
    public Long getCodigoPlan() { return codigoPlan; }
    public Long getIdUsuarioCajero() { return idUsuarioCajero; }
    public LocalDateTime getFechaHoraCobro() { return fechaHoraCobro; }
    public String getDescripcion() { return descripcion; }
    public BigDecimal getMontoTotal() { return montoTotal; }
    public int getCantidadCuotas() { return cantidadCuotas; }
    public boolean isAnulado() { return anulado; }
    public List<Pago> getPagos() { return pagos; }
}
