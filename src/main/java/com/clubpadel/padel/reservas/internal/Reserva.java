package com.clubpadel.padel.reservas.internal;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.reservas.EstadoReserva;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Un socio anotado en una clase (una agenda en una fecha).
 * El estado solo cambia con los métodos de abajo, que controlan
 * que el cambio tenga sentido (no se cancela una reserva ya cancelada, etc.).
 */
@Entity
@Table(name = "reserva")
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idReserva;

    @Column(nullable = false)
    private Long idSocio;

    @Column(nullable = false)
    private Long idAgenda;

    @Column(nullable = false)
    private LocalDate fechaClase;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoReserva estado;

    @Column(nullable = false)
    private LocalDateTime fechaHoraReserva;

    /** El plan del que se descontó el pase al reservar. */
    @Column(nullable = false)
    private Long idPlanActual;

    protected Reserva() {
    }

    public Reserva(Long idSocio, Long idAgenda, LocalDate fechaClase, Long idPlanActual, LocalDateTime ahora) {
        this.idSocio = idSocio;
        this.idAgenda = idAgenda;
        this.fechaClase = fechaClase;
        this.idPlanActual = idPlanActual;
        this.fechaHoraReserva = ahora;
        this.estado = EstadoReserva.RESERVADA;
    }

    public boolean estaReservada() {
        return estado == EstadoReserva.RESERVADA;
    }

    public void cancelar() {
        exigirReservada("cancelar");
        estado = EstadoReserva.CANCELADA;
    }

    public void marcarPresente() {
        exigirReservada("registrar el ingreso de");
        estado = EstadoReserva.PRESENTE;
    }

    public void marcarAusente() {
        exigirReservada("marcar ausente");
        estado = EstadoReserva.AUSENTE;
    }

    private void exigirReservada(String accion) {
        if (!estaReservada()) {
            throw new ReglaNegocioException("No se puede " + accion + " una reserva en estado "
                    + estado.getEtiqueta().toLowerCase() + ".");
        }
    }

    public Long getIdReserva() { return idReserva; }
    public Long getIdSocio() { return idSocio; }
    public Long getIdAgenda() { return idAgenda; }
    public LocalDate getFechaClase() { return fechaClase; }
    public EstadoReserva getEstado() { return estado; }
    public LocalDateTime getFechaHoraReserva() { return fechaHoraReserva; }
    public Long getIdPlanActual() { return idPlanActual; }
}
