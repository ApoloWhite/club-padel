package com.clubpadel.padel.planes.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Registro de una devolución manual de pases: quién, cuántos, cuándo y por qué. */
@Entity
@Table(name = "ajuste_pases")
public class AjustePases {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idAjuste;

    @Column(nullable = false)
    private Long idPlanActual;

    @Column(nullable = false)
    private int cantidad;

    @Column(nullable = false, length = 200)
    private String motivo;

    @Column(nullable = false)
    private Long idUsuario;

    @Column(nullable = false)
    private LocalDateTime fechaHora;

    private Long idReserva;

    protected AjustePases() {
    }

    public AjustePases(Long idPlanActual, int cantidad, String motivo, Long idUsuario,
                       LocalDateTime fechaHora, Long idReserva) {
        this.idPlanActual = idPlanActual;
        this.cantidad = cantidad;
        this.motivo = motivo;
        this.idUsuario = idUsuario;
        this.fechaHora = fechaHora;
        this.idReserva = idReserva;
    }

    public Long getIdAjuste() { return idAjuste; }
    public Long getIdPlanActual() { return idPlanActual; }
    public int getCantidad() { return cantidad; }
    public String getMotivo() { return motivo; }
    public Long getIdUsuario() { return idUsuario; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public Long getIdReserva() { return idReserva; }
}
