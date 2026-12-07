package com.clubpadel.padel.planes.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Lo que se vende: "Pack 8: 8 pases, 45 días, $56.000". */
@Entity
@Table(name = "plan")
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long codigoPlan;

    @Column(nullable = false, length = 50)
    private String nombre;

    @Column(length = 300)
    private String descripcion;

    @Column(nullable = false)
    private int cantidadPases;

    @Column(nullable = false)
    private int diasVigencia;

    @Column(nullable = false)
    private int horasLimiteCancelacion;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(nullable = false)
    private boolean activo = true;

    protected Plan() {
    }

    public Plan(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    public void actualizar(String nombre, String descripcion, int cantidadPases, int diasVigencia,
                           int horasLimiteCancelacion, BigDecimal precio) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.cantidadPases = cantidadPases;
        this.diasVigencia = diasVigencia;
        this.horasLimiteCancelacion = horasLimiteCancelacion;
        this.precio = precio;
    }

    public Long getCodigoPlan() { return codigoPlan; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public int getCantidadPases() { return cantidadPases; }
    public int getDiasVigencia() { return diasVigencia; }
    public int getHorasLimiteCancelacion() { return horasLimiteCancelacion; }
    public BigDecimal getPrecio() { return precio; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
